import java.util.Properties
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

// Machine-specific settings: SDK path, where the signing key and the Play bundles live.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "eu.clearhabits.app"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "eu.clearhabits.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "1.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("keystore/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        // App signing key for the Play bundle. Key and password are kept outside the repo:
        // appSigning.keystoreProperties in local.properties names the file with storeFile
        // (relative to that file), passwords and alias. Without that entry release builds stay
        // unsigned and copyReleaseBundle fails.
        val releaseProps = localProperties.getProperty("appSigning.keystoreProperties")?.let { file(it) }
        if (releaseProps != null && releaseProps.exists()) {
            val p = Properties()
            releaseProps.inputStream().use { p.load(it) }
            create("release") {
                storeFile = releaseProps.resolveSibling(p.getProperty("storeFile"))
                storePassword = p.getProperty("storePassword")
                keyAlias = p.getProperty("keyAlias")
                keyPassword = p.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
            // Own package id, so the debug build installs next to a store version.
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // The release build as R8 leaves it, installable for tests without the release key.
        create("minified") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".debug"
        }
    }

    // Same package id as debug, so the same app name.
    sourceSets.getByName("minified").res.directories.add("src/debug/res")
    // For the test of the migrations.
    sourceSets.getByName("androidTest").assets.directories.add("$projectDir/schemas")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        // For the version number on the info screen.
        buildConfig = true
    }

    androidResources { generateLocaleConfig = true }
}

ksp {
    arg("room.generateKotlin", "true")
    // Schema history in the repo, so later versions can test their migrations against it.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore.preferences)
    implementation(libs.coroutines.android)
    implementation(libs.serialization.json)
    // Signs in to Google Drive.
    implementation(libs.play.services.auth)
    implementation(libs.reorderable)
    implementation(libs.androidx.core.remoteviews)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.coroutines.test)
    androidTestImplementation(libs.room.testing)
    debugImplementation(libs.compose.ui.test.manifest)
}

// Copy the Play Store app bundle to playStore.bundleDir from local.properties, else to apk/,
// named with version name and code (clearhabits-1.0-1.aab).
val copyReleaseBundle = tasks.register<Copy>("copyReleaseBundle") {
    // Look into the file itself: an unsigned bundle of an earlier run may still lie there.
    doFirst {
        source.files.forEach { bundle ->
            val signed = ZipFile(bundle).use { zip ->
                zip.entries().asSequence().any { it.name.matches(Regex("META-INF/[^/]+\\.(RSA|EC|DSA)")) }
            }
            if (!signed) throw GradleException("Release bundle is unsigned: set appSigning.keystoreProperties")
        }
    }
    from(layout.buildDirectory.dir("outputs/bundle/release")) { include("*.aab") }
    into(localProperties.getProperty("playStore.bundleDir")?.let { file(it) } ?: rootProject.file("apk"))
    rename { "clearhabits-${android.defaultConfig.versionName}-${android.defaultConfig.versionCode}.aab" }
}
tasks.matching { it.name == "bundleRelease" }.configureEach { finalizedBy(copyReleaseBundle) }
