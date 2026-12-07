import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

/** One version source for the app: `version.properties` at the repository root. */
val versionProperties = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}

/** `version.properties` is the only source; the release job rewrites it before building. */
fun versionSetting(name: String): String =
    versionProperties.getProperty(name)
        ?: error("$name is missing from version.properties")

val generateChangelogAsset = tasks.register<Copy>("generateChangelogAsset") {
    from(rootProject.file("CHANGELOG_SHORT.md"))
    into(layout.buildDirectory.dir("generated/changelog"))
}

// Nothing runs before assets are merged and before unit tests read the file.
tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(generateChangelogAsset) }
tasks.withType<Test>().configureEach { dependsOn(generateChangelogAsset) }

android {
    namespace = "com.smileyfaceskobochka.timesynccompanion"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.smileyfaceskobochka.timesynccompanion"
        minSdk = 26
        targetSdk = 35
        versionCode = versionSetting("VERSION_CODE").toInt()
        versionName = versionSetting("VERSION_NAME")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        // Optional: uncomment if native C++ NDK library is needed
        // externalNativeBuild {
        //     cmake {
        //         cppFlags += "-std=c++20"
        //     }
        // }
    }

    // externalNativeBuild {
    //     cmake {
    //         path = file("src/main/cpp/CMakeLists.txt")
    //         version = "3.22.1"
    //     }
    // }

    signingConfigs {
        create("release") {
            // The keystore is never committed. Locally, point KEYSTORE_PATH at the
            // preserved key; in CI the release workflow decodes KEYSTORE_BASE64.
            val keystorePath = System.getenv("KEYSTORE_PATH")
                ?: rootProject.file("app/release.keystore").absolutePath
            storeFile = file(keystorePath)
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlinOptions {
        jvmTarget = "21"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/changelog").get().asFile)

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.10.0")

    // Material 3 & Compose UI
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Jetpack Glance Widget (Latest stable Material 3 widget engine)
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("androidx.glance:glance-material3:1.1.1")

    // Jetpack DataStore Preferences for Widget State persistence
    implementation("androidx.datastore:datastore-preferences:1.1.2")

    // Kotlinx Serialization & Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")

    // AndroidX WorkManager for background daily schedule syncing
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    // Ktor HTTP Client for REST API
    val ktorVersion = "3.0.3"
    implementation("io.ktor:ktor-client-core:$ktorVersion")
    implementation("io.ktor:ktor-client-okhttp:$ktorVersion")
    implementation("io.ktor:ktor-client-content-negotiation:$ktorVersion")
    implementation("io.ktor:ktor-serialization-kotlinx-json:$ktorVersion")
    implementation("io.ktor:ktor-client-logging:$ktorVersion")

    // Testing & Debugging
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
