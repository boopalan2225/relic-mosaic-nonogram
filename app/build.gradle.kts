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

android {
    namespace = "com.clevercorner.relic"
    compileSdk {
        version = release(37) {
            minorApiLevel = 0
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
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}