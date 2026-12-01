import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)

    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

val featureVersionSuffix = providers.gradleProperty("featureVersionSuffix").get()

android {
    namespace = "nodomain.greensnowapps.lightsignals"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "nodomain.greensnowapps.lightsignals"
        minSdk = 30
        targetSdk = 37
        versionCode = providers.gradleProperty("watchVersionCode").get().toInt()
        versionName = providers.gradleProperty("appVersionName").get()
        testInstrumentationRunner = "nodomain.greensnowapps.lightsignals.testing.LightSignalsTestRunner"
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
    }

    buildTypes {
        getByName("debug") {
            versionNameSuffix = "-$featureVersionSuffix-debug"
        }
        create("uitest") {
            initWith(getByName("debug"))
            versionNameSuffix = "-$featureVersionSuffix-uitest"
            applicationIdSuffix = ".uitest"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("debug")
        }
        release {
            optimization { enable = true }
        }
        create("releasecheck") {
            initWith(getByName("release"))
            versionNameSuffix = "-$featureVersionSuffix-releasecheck"
            applicationIdSuffix = ".uitest"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            optimization { enable = true }
        }
    }
    testBuildType = "uitest"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    sourceSets.getByName("test") {
        kotlin.directories += rootProject.file("test-support/src/main/kotlin").path
        resources.directories += rootProject.file("test-support/src/main/resources").path
    }
    sourceSets.getByName("androidTest").kotlin.directories += rootProject.file("instrumentation-support/src/main/kotlin").path
    sourceSets.getByName("releasecheck") {
        manifest.srcFile("src/uitest/AndroidManifest.xml")
        res.directories += "src/uitest/res"
    }
    testOptions.execution = "ANDROIDX_TEST_ORCHESTRATOR"
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

configurations.named("uitestImplementation") {
    extendsFrom(configurations.getByName("debugImplementation"))
}

dependencies {
    implementation(project(":core"))

    implementation(libs.play.services.wearable)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.compose.material)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.wear.tooling.preview)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.material3.android)
    implementation(libs.androidx.runtime)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(libs.hilt.android.testing)
    androidTestImplementation(libs.androidx.multidex)
    kspAndroidTest(libs.hilt.android.compiler)
    androidTestUtil(libs.androidx.test.orchestrator)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)


    implementation ("androidx.compose.ui:ui:1.13.0")
    implementation("androidx.compose.ui:ui-android:1.13.0")
    implementation("androidx.compose.ui:ui-tooling-preview:1.13.0")

    // Compose for Wear OS dependencies
    implementation("androidx.wear.compose:compose-material3:1.7.2")
    // Foundation is additive, so you can use the mobile version in your Wear OS app.
    implementation("androidx.wear.compose:compose-foundation:1.7.2")
    // Wear OS preview annotations
    implementation("androidx.wear.compose:compose-ui-tooling:1.7.2")


    implementation ("androidx.constraintlayout:constraintlayout-compose:1.1.2")

    //Datastore
    implementation ("androidx.datastore:datastore-preferences:1.3.0")

    // Hilt
    implementation("com.google.dagger:hilt-android:2.60.1")
    ksp("com.google.dagger:hilt-android-compiler:2.60.1")
    // Hilt support for Compose
    implementation("androidx.hilt:hilt-navigation-compose:1.4.0")

    val lifecycleVersion = "2.11.1"
    implementation("androidx.lifecycle:lifecycle-runtime-compose:$lifecycleVersion")
    implementation ("androidx.lifecycle:lifecycle-viewmodel-compose:$lifecycleVersion")
    implementation ("androidx.lifecycle:lifecycle-viewmodel-compose-android:$lifecycleVersion")
    // optional - ProcessLifecycleOwner provides a lifecycle for the whole application process
    implementation("androidx.lifecycle:lifecycle-process:$lifecycleVersion")

    implementation("com.google.android.gms:play-services-wearable:20.0.1")
    implementation ("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.11.0")

    // Horologist library
    implementation("com.google.android.horologist:horologist-datalayer-watch:0.7.15")
    implementation("com.google.android.horologist:horologist-datalayer:0.7.15")

    implementation("androidx.core:core-splashscreen:1.2.0")

//
//    // If you are using Compose Navigation, use the Wear OS version (NOT THE MOBILE VERSION).
//    // Uncomment the line below and update the version number.
//    // implementation("androidx.wear.compose:compose-navigation:1.5.0-beta03")
//
//    // Testing
//    testImplementation("junit:junit:4.13.2")
//    androidTestImplementation("androidx.test.ext:junit:1.1.3")
//    androidTestImplementation("androidx.test.espresso:espresso-core:3.4.0")
//    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.0.3")
//    debugImplementation("androidx.compose.ui:ui-tooling:1.4.1")

    // Curved support for sliders & text on a round device
//    implementation ("androidx.wear.compose:compose-material-curved:1.1.0")
}
