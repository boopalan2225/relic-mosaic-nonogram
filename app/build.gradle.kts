plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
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
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
        }
        release {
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
}

composeCompiler {
    // Teaches the compiler that this app's `List`s and `ImageBitmap`s are
    // never mutated in place, which is what lets ~30 composables taking
    // them as parameters skip recomposition. Each entry carries its
    // justification in the file itself.
    stabilityConfigurationFile = layout.projectDirectory.file("compose-stability.conf")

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
    implementation(libs.androidx.compose.ui.tooling.preview)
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
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}