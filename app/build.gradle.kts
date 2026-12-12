import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
}

// Telemetry is live only once a real google-services.json replaces the
// checked-in placeholder. Derived from the file itself rather than from a
// flag somebody has to remember to flip in a second place: drop the real
// file in and Analytics, Crashlytics and the R8 mapping upload all wake up
// together; leave the placeholder and nothing is ever sent to a project we
// do not own. See analytics/Telemetry.kt.
val firebaseConfigured: Boolean = file("google-services.json")
    .takeIf { it.exists() }
    ?.readText()
    ?.contains("relic-placeholder")
    ?.not()
    ?: false

// --- Versioning ---------------------------------------------------------
// Two numbers, both in /version.properties (the single source):
//
//   versionName  MAJOR.MINOR.PATCH, the marketing version. Edited by hand.
//   buildNumber  Play's versionCode. The number the NEXT release carries.
//                Never edited by hand: a release build bumps it itself.
//
// A release build (assembleRelease / bundleRelease, however they were
// triggered -- `build` included) uses buildNumber as it stands, and ONLY once
// it has succeeded does it write buildNumber + 1 back, so a failed build
// never burns a number and no two artifacts ever share one. Debug and
// benchmark builds read the file but never write it. Commit the bumped file.
//
// CI that owns its own counter: `-PbuildNumber=N`. The file is then left alone.
val versionFile: File = rootProject.layout.projectDirectory.file("version.properties").asFile
val buildNumberOverride: Int? = providers.gradleProperty("buildNumber").orNull?.toInt()

val versionProps: Provider<Properties> = providers
    .fileContents(rootProject.layout.projectDirectory.file("version.properties"))
    .asText
    .map { text -> Properties().apply { load(text.reader()) } }

val appVersionName: String = versionProps.get().getProperty("versionName")?.trim().let { name ->
    require(name != null && Regex("""\d+\.\d+\.\d+""").matches(name)) {
        "version.properties: versionName must be MAJOR.MINOR.PATCH, got '$name'"
    }
    name
}

val appBuildNumber: Int = (buildNumberOverride ?: versionProps.get().getProperty("buildNumber")?.trim()?.toIntOrNull())
    .let { number ->
        require(number != null && number >= 1) {
            "version.properties: buildNumber must be a whole number >= 1, got '$number'"
        }
        number
    }

/**
 * Writes `used + 1` back to version.properties -- but only if the file still
 * says `used`. That makes it idempotent: `assembleRelease bundleRelease` in
 * one invocation runs this twice and must bump once. A top-level class (not a
 * lambda) so the configuration cache has nothing script-shaped to serialise.
 */
class BumpBuildNumber(private val file: File, private val used: Int) : Action<Task>, java.io.Serializable {
    override fun execute(task: Task) {
        val line = Regex("(?m)^buildNumber=(\\d+)\\s*$")
        val text = file.readText()
        if (line.find(text)?.groupValues?.get(1)?.toInt() != used) return
        file.writeText(line.replace(text, "buildNumber=${used + 1}"))
    }
}

if (buildNumberOverride == null) {
    tasks.configureEach {
        if (name == "assembleRelease" || name == "bundleRelease") {
            doLast(BumpBuildNumber(versionFile, appBuildNumber))
        }
    }
}

// `./gradlew printVersion` -- what would a build get right now? Values are
// captured at configuration time so the task stays configuration-cache safe.
tasks.register("printVersion") {
    val name = appVersionName
    val build = appBuildNumber
    doLast {
        println("Version name : $name")
        println("Build number : $build")
    }
}

// --- AdMob IDs ----------------------------------------------------------
// One place, one pair of sets. The App ID goes to the manifest through a
// placeholder and the three unit IDs through BuildConfig, so no Kotlin file
// carries an ID and no ID can be left behind by a half-finished swap.
//
// TEST: Google's own published sample IDs. They always serve a clearly
// labelled test creative, never real revenue, and are safe on any device.
// PRODUCTION: Relic's AdMob account. Used by `release` only; see its block.
// AdMob IDs are not secrets -- every APK carries them in plain sight -- so
// they are fine to keep in source.
class AdIds(val appId: String, val banner: String, val interstitial: String, val rewarded: String) {
    companion object {
        val Test = AdIds(
            appId = "ca-app-pub-3940256099942544~3347511713",
            banner = "ca-app-pub-3940256099942544/6300978111",
            interstitial = "ca-app-pub-3940256099942544/1033173712",
            rewarded = "ca-app-pub-3940256099942544/5224354917",
        )
        val Production = AdIds(
            appId = "ca-app-pub-1760636730140464~8043157760",
            banner = "ca-app-pub-1760636730140464/9108827426",
            interstitial = "ca-app-pub-1760636730140464/2463528026",
            rewarded = "ca-app-pub-1760636730140464/4163622500",
        )
    }
}


/*
val releaseAdMobAppId = getAdMobProp("admobAppId", "ADMOB_APP_ID", "ca-app-pub-3940256099942544~3347511713")
val releaseRewardedAdUnitId = getAdMobProp("admobRewardedId", "ADMOB_REWARDED_AD_UNIT_ID", "ca-app-pub-3940256099942544/5224354917")
val releaseInterstitialAdUnitId = getAdMobProp("admobInterstitialId", "ADMOB_INTERSTITIAL_AD_UNIT_ID", "ca-app-pub-3940256099942544/1033173712")
val releaseBannerAdUnitId = getAdMobProp("admobBannerId", "ADMOB_BANNER_AD_UNIT_ID", "ca-app-pub-3940256099942544/6300978111")

 */

/** Applies one set of [AdIds] to a build type or to the default config. */
fun com.android.build.api.dsl.VariantDimension.applyAdIds(ids: AdIds) {
    manifestPlaceholders["admobAppId"] = ids.appId
    buildConfigField("String", "ADMOB_BANNER_ID", "\"${ids.banner}\"")
    buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"${ids.interstitial}\"")
    buildConfigField("String", "ADMOB_REWARDED_ID", "\"${ids.rewarded}\"")
}

// --- Release signing ----------------------------------------------------
// The upload keystore and its passwords are the only genuine secrets this
// build has. Lose them and you can never update this listing again; leak
// them and somebody else can. So they live nowhere in git: *.jks and
// keystore.properties are both ignored, and keystore.properties.template
// is the only tracked trace of them.
//
// Resolution order, first hit wins:
//
//   1. Environment -- RELIC_KEYSTORE_FILE and friends. What CI injects.
//   2. /keystore.properties -- a local, ignored file. See the template.
//   3. Nothing. The release build then comes out UNSIGNED, which fails
//      loudly at install time. The outcome worth engineering against is a
//      "successful" release quietly signed with the debug key: that
//      artifact looks fine right up until Play rejects it.
class SigningSecrets(
    val storeFile: File,
    val storePassword: String,
    val keyAlias: String,
    val keyPassword: String,
)

/** The four values from [read], or null when the first one is absent. */
fun signingSecrets(source: String, read: (String) -> String?): SigningSecrets? {
    val path = read("RELIC_KEYSTORE_FILE") ?: return null
    fun required(key: String): String = requireNotNull(read(key)) {
        "$source supplies RELIC_KEYSTORE_FILE but not $key. All four are needed."
    }
    return SigningSecrets(
        storeFile = rootProject.file(path),
        storePassword = required("RELIC_KEYSTORE_PASSWORD"),
        keyAlias = required("RELIC_KEY_ALIAS"),
        keyPassword = required("RELIC_KEY_PASSWORD"),
    )
}

val releaseSigning: SigningSecrets? = signingSecrets("The environment") { name ->
    providers.environmentVariable(name).orNull?.takeIf(String::isNotBlank)
} ?: providers
    .fileContents(rootProject.layout.projectDirectory.file("keystore.properties"))
    .asText
    .orNull
    ?.let { text ->
        val props = Properties().apply { load(text.reader()) }
        signingSecrets("keystore.properties") { name ->
            props.getProperty(name)?.trim()?.takeIf(String::isNotEmpty)
        }
    }

android {
    namespace = "com.clevercorner.relic"
    compileSdk {
        // 37.1, not 37.0: the Compose BOM's foundation, animation and
        // ui-tooling artifacts declare it as their minimum compile target.
        // Compiling against a newer API says nothing about which devices can
        // install the app -- that is minSdk -- nor which runtime behaviours
        // it opts into, which is targetSdk. Both are unchanged.
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.clevercorner.relic"
        minSdk = 26
        targetSdk = 37
        versionCode = appBuildNumber
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("boolean", "FIREBASE_ENABLED", firebaseConfigured.toString())

        // Every build starts on Google's published TEST ads. Only `release`
        // switches to Relic's real ones, below.
        applyAdIds(AdIds.Test)
    }

    signingConfigs {
        // Created only when the secrets resolved. A missing keystore leaves
        // `release` with no signing config at all, which is the loud
        // failure the comment above argues for.
        releaseSigning?.let { secrets ->
            create("release") {
                storeFile = secrets.storeFile
                storePassword = secrets.storePassword
                keyAlias = secrets.keyAlias
                keyPassword = secrets.keyPassword
                // minSdk is 26, so every device that can install this app
                // verifies v2 or better. v1 is JAR signing: slower to
                // verify, and the scheme the Janus-class attacks target.
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            // Debug installs side by side with the Play Store build instead of
            // overwriting it. The launcher label gets its "[Debug]" tag from
            // src/debug/res/values/strings.xml, which overrides main's app_name.
            //
            // Heads-up: Play Games and AdMob IDs are tied to the package name,
            // so the .debug variant needs its own Play Games credential to sign
            // in. Release keeps the plain com.clevercorner.relic id.
            applicationIdSuffix = ".debug"
            // Release keeps the bare version; everything else is visibly not.
            versionNameSuffix = "-debug"
            // Nothing worth symbolicating, and uploading would slow the
            // edit-run loop for no benefit.
            configure<com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension> {
                mappingFileUploadEnabled = false
            }
        }
        release {
            // Unsigned when the keystore is absent -- see `releaseSigning`.
            signingConfig = signingConfigs.findByName("release")
            // The one and only build type that serves real ads. Debug and
            // benchmark installs are the ones that end up on a developer's
            // own phone, where a stray tap on a live ad is an invalid-traffic
            // strike against the AdMob account. Release is what Play ships.
            applyAdIds(AdIds.Production)
            // R8 is on, so a stack trace is unreadable without the mapping
            // file. Uploading it talks to Firebase, which the placeholder
            // credentials cannot do -- hence the gate.
            configure<com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension> {
                mappingFileUploadEnabled = firebaseConfigured
            }
            // R8 was entirely off. `optimization { enable = false }`
            // disables the whole pipeline -- shrinking, obfuscation, the
            // lot -- so the release build shipped every unused class in
            // Play Services Ads and ran none of Compose's release-mode
            // optimisations. The single largest cheap win in this module,
            // and it was one line.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        // Release code, measurable. Judge performance here, never on debug:
        // a debuggable build runs Compose noticeably slower and makes every
        // frame-time number pessimistic. Same R8 pipeline as release, debug
        // signing so it installs locally, `profileable` (src/benchmark) so
        // `dumpsys gfxinfo` and Perfetto can still read it. Installs side by
        // side with both other variants.
        create("benchmark") {
            initWith(getByName("release"))
            // `initWith(release)` copied release's real ad IDs across. This
            // build lives on test phones, so put the test ones back.
            applyAdIds(AdIds.Test)
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            applicationIdSuffix = ".benchmark"
            versionNameSuffix = "-benchmark"
            // A measurement build, not one anybody will read a crash from.
            configure<com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension> {
                mappingFileUploadEnabled = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        // Gates the Settings "Developer Tools" section (BuildConfig.DEBUG) --
        // the only thing this flag is for here, so it is not left on for a
        // feature nobody uses yet.
        buildConfig = true
    }

    androidResources {
        // Delivery art is already WebP. Re-compressing it in the APK wastes
        // build time and gains nothing.
        noCompress += "webp"
        // Every AndroidX and Play Services artifact brings its own ~80
        // translations along. Without this they are all packaged, for
        // strings nothing in this app can ever show. Only the languages the
        // app itself ships are kept.
        // Add a language here on the same commit that adds its values-xx
        // folder, or the translation will be built and then dropped.
        // A language-only tag does NOT match a region-qualified folder: "pt"
        // keeps values-pt but silently drops values-pt-rBR. So Brazilian
        // Portuguese and Simplified Chinese are listed with their region,
        // in resource-config syntax, exactly like the folder name.
        // Indonesian is listed as both "id" and "in": Android's legacy code
        // is "in" and the res folder is values-in.
        localeFilters += listOf(
            "en", "ar", "bn", "cs", "da", "de", "el", "es", "fa", "fi",
            "fil", "tl", "fr", "he", "iw", "hi", "hu", "id", "in", "it",
            "ja", "ko", "ms", "nb", "no", "nl", "pl", "pt", "pt-rBR", "ro",
            "ru", "sv", "th", "tr", "uk", "ur", "vi", "zh-rCN", "zh-rTW",
        )
    }

    lint {
        // Severity overrides, each with its reason, live in lint.xml.
        lintConfig = file("lint.xml")
        // A release must not ship past a lint error. This is the default;
        // it is written down so nobody "fixes" a red build by flipping it.
        abortOnError = true
    }
}

composeCompiler {
    // Teaches the compiler that this app's `List`s and `ImageBitmap`s are
    // never mutated in place, which is what lets ~30 composables taking
    // them as parameters skip recomposition. Each entry carries its
    // justification in the file itself.
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose-stability.conf"))

    // Opt-in, because it slows the build and is not wanted on a normal
    // edit-compile cycle:
    //
    //   ./gradlew assembleRelease -PcomposeMetrics
    //
    // Reports land in build/compose-metrics and build/compose-reports.
    // `*-composables.txt` lists every composable with its skippability;
    // `*-classes.txt` lists every class inferred as unstable. The second
    // is the one that matters -- guessing at stability is how you end up
    // annotating things that were already fine and missing the one that
    // was not.
    if (project.findProperty("composeMetrics") != null) {
        metricsDestination = layout.buildDirectory.dir("compose-metrics")
        reportsDestination = layout.buildDirectory.dir("compose-reports")
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.play.services.ads)
    implementation(libs.play.services.games)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.config)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.play.review)
    implementation(libs.play.app.update)
    implementation(libs.play.billing)
    implementation(libs.user.messaging.platform)
    implementation(libs.androidx.profileinstaller)
    // Names every composable in a Perfetto trace, so "the first frame of the
    // map takes 150 ms" becomes "this composable takes 40 of them". It adds
    // a trace section per composable, which is its own cost, so it ships in
    // the measurement build only -- never in release.
    "benchmarkImplementation"(libs.androidx.compose.runtime.tracing)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}