import java.util.Properties

plugins {
    id("com.android.application")
    // The Flutter Gradle Plugin must be applied after the Android and Kotlin Gradle plugins.
    id("dev.flutter.flutter-gradle-plugin")
}

// Jeti's release key, described in android/key.properties (kept out of
// version control, as is the key it points to). Every Jeti.apk on the GitHub
// releases must be signed with it, or Android won't let it update the Jeti
// already installed. So a release build without a usable key.properties
// stops with an error rather than quietly signing with the debug key. To
// try out a release build anyway, set JETI_DEBUG_SIGNED_RELEASE=1.
val keystoreProperties = Properties()
val releaseKeyProblem: String? = run {
    val file = rootProject.file("key.properties")
    if (!file.exists()) return@run "android/key.properties is missing."
    file.inputStream().use { keystoreProperties.load(it) }
    val missing = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
        .filter { keystoreProperties.getProperty(it).isNullOrBlank() }
    if (missing.isNotEmpty()) return@run "android/key.properties has no ${missing.joinToString()}."
    val store = project.file(keystoreProperties.getProperty("storeFile"))
    if (!store.exists()) return@run "The key in android/key.properties isn't there: $store"
    null
}
val debugSignedReleaseAllowed = System.getenv("JETI_DEBUG_SIGNED_RELEASE") == "1"

android {
    namespace = "com.bersamamus.jeti"
    compileSdk = flutter.compileSdkVersion
    ndkVersion = flutter.ndkVersion

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        applicationId = "com.bersamamus.jeti"
        minSdk = flutter.minSdkVersion
        targetSdk = flutter.targetSdkVersion
        // From the version in pubspec.yaml: name+code, e.g. 1.1.0+2.
        versionCode = flutter.versionCode
        versionName = flutter.versionName
    }

    signingConfigs {
        if (releaseKeyProblem == null) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
}

// Debug builds never need the release key; only stop a release build that
// would otherwise be signed with the debug key.
gradle.taskGraph.whenReady {
    val buildsRelease = allTasks.any { it.project == project && it.name.endsWith("Release") }
    if (buildsRelease && releaseKeyProblem != null && !debugSignedReleaseAllowed) {
        throw GradleException(
            "Can't sign a release build with Jeti's key: $releaseKeyProblem " +
                "Set JETI_DEBUG_SIGNED_RELEASE=1 to sign it with the debug key instead (never publish that APK)."
        )
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

flutter {
    source = "../.."
}
