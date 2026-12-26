import com.google.firebase.crashlytics.buildtools.gradle.CrashlyticsExtension
import dev.detekt.gradle.extensions.DetektExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile
import java.time.Duration
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.services)
    alias(libs.plugins.firebase.crashlytics)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

val versionProps =
    rootProject.file("version.properties").inputStream().use { stream ->
        Properties().apply { load(stream) }
    }

android {
    namespace = "com.kingpaging.qwelcome"
    // androidx.lifecycle 2.11.0 requires compiling against API 37+
    compileSdk = 37
    testBuildType = providers.gradleProperty("testBuildType").orElse("debug").get()
    require(testBuildType in setOf("debug", "smoke")) { "testBuildType must be debug or smoke" }

    defaultConfig {
        // Never changes, whatever the app is called: a new ID would be a different app to Android,
        // so installed copies could not update and their templates would stay behind.
        applicationId = "com.kingpaging.qwelcome"
        minSdk = 26
        targetSdk = 36
        versionCode =
            requireNotNull(versionProps.getProperty("VERSION_CODE")) {
                "VERSION_CODE missing from version.properties"
            }.toInt()
        versionName =
            requireNotNull(versionProps.getProperty("VERSION_NAME")) {
                "VERSION_NAME missing from version.properties"
            }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            // Read from environment variables (CI) or local properties
            val envKeystorePath = System.getenv("KEYSTORE_FILE")
            val keystoreFile =
                when {
                    // CI: use environment variable path (relative to root project)
                    envKeystorePath != null -> rootProject.file(envKeystorePath)
                    // Local: check for keystore in root project
                    else -> rootProject.file("qwelcome-release.keystore")
                }

            if (keystoreFile.exists()) {
                storeFile = keystoreFile
                storePassword = System.getenv("KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("KEY_ALIAS") ?: "qwelcome"
                keyPassword = System.getenv("KEY_PASSWORD") ?: ""
            }
        }
    }

    buildTypes {
        debug {
            // Installs beside the real app, so trying a build or running device tests on a
            // technician's phone never touches their profile and templates.
            applicationIdSuffix = ".debug"
            // The update check ignores text after "+". A "-debug" suffix would rank below the release.
            versionNameSuffix = "+debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        create("smoke") {
            initWith(getByName("release"))
            applicationIdSuffix = ".smoke"
            versionNameSuffix = "+smoke"
            proguardFile("proguard-smoke.pro")
            // Exercise release shrinking without requiring production signing credentials.
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            configure<CrashlyticsExtension> {
                mappingFileUploadEnabled = false
                nativeSymbolUploadEnabled = false
            }
        }
    }
    sourceSets {
        // Shared fakes are compiled into tests only, for every tested build type.
        getByName("test").kotlin.directories.add("src/sharedTest/kotlin")
        getByName("androidTest").kotlin.directories.add("src/sharedTest/kotlin")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        // Renovate reports new versions.
        disable += setOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion")
        error += "UnusedResources"
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        // Screen tests in sharedTest also run on the computer and need the texts of the app.
        unitTests.isIncludeAndroidResources = true
    }
}

// Android itself for the screen tests on the computer, about 300 MB. Gradle fetches it like every other library,
// so the pipeline keeps it. Robolectric would download it by itself in every run. Each version needs its own
// configuration, or Gradle would keep only the newest.
val robolectricAndroid8 = configurations.create("robolectricAndroid8") { isTransitive = false }
val robolectricAndroid15 = configurations.create("robolectricAndroid15") { isTransitive = false }
val copyRobolectricAndroid =
    tasks.register<Sync>("copyRobolectricAndroid") {
        from(robolectricAndroid8, robolectricAndroid15)
        into(layout.buildDirectory.dir("robolectric"))
    }
tasks.withType<Test>().configureEach {
    dependsOn(copyRobolectricAndroid)
    // A screen that never comes to rest would otherwise hold the build until the pipeline gives up.
    timeout.set(Duration.ofMinutes(10))
    systemProperty("robolectric.dependency.dir", copyRobolectricAndroid.get().destinationDir.path)
}

tasks.withType<KotlinJvmCompile>().configureEach {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

extensions.configure<DetektExtension> {
    buildUponDefaultConfig.set(true)
    config.setFrom(file("detekt.yml"))
    baseline.set(file("detekt-baseline.xml"))
}

dependencies {
    implementation(project(":proto"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.datastore)
    implementation(libs.androidx.datastore.core)
    implementation(libs.androidx.splashscreen)
    // Navigation Compose
    implementation(libs.androidx.navigation.compose)
    // QR Code generation with styling support
    implementation(libs.qrose)
    // JSON serialization for import/export
    implementation(libs.kotlinx.serialization.json)
    // Firebase (BOM manages versions)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.crashlytics)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.mockk)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.junit)
    testImplementation(libs.androidx.espresso.intents)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    robolectricAndroid8(libs.robolectric.android8)
    robolectricAndroid15(libs.robolectric.android15)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.zxing.core)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.espresso.intents)
    androidTestUtil(libs.androidx.test.services)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    "smokeImplementation"(libs.androidx.compose.ui.test.manifest)
}
