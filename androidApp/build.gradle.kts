import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.googleServices)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.uiToolingPreview)
    implementation(libs.koin.android)
    implementation(platform(libs.firebase.bom))
    implementation(libs.razorpay.checkout)
    debugImplementation(libs.compose.uiTooling)
}

android {
    namespace = "org.bhargav.jansho"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "org.bhargav.jansho"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        val ciVersionCode = providers.environmentVariable("VERSION_CODE").orNull?.toIntOrNull()
        versionCode = ciVersionCode ?: 1
        versionName = if (ciVersionCode != null) "1.0.$ciVersionCode" else "1.0"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }
    flavorDimensions += "track"
    flavorDimensions += "product"
    productFlavors {
        create("dev") {
            dimension = "track"
            isDefault = true
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-dev"
            buildConfigField("String", "API_BASE_URL", "\"https://dev.api.jansho.com\"")
            buildConfigField("String", "APP_TRACK", "\"dev\"")
            buildConfigField("long", "FIREBASE_PROJECT_NUMBER", "562526054499L")
        }
        create("prod") {
            dimension = "track"
            buildConfigField("String", "API_BASE_URL", "\"https://api.jansho.com\"")
            buildConfigField("String", "APP_TRACK", "\"prod\"")
            val prodServices = file("src/prod/google-services.json")
            val prodProjectNumber = if (prodServices.isFile) {
                Regex("\"project_number\"\\s*:\\s*\"(\\d+)\"")
                    .find(prodServices.readText())
                    ?.groupValues
                    ?.get(1)
                    ?: "0"
            } else {
                "0"
            }
            buildConfigField("long", "FIREBASE_PROJECT_NUMBER", "${prodProjectNumber}L")
        }
        create("pos") {
            dimension = "product"
            applicationId = "org.bhargav.jansho"
            resValue("string", "app_name", "Jansho PoS")
            buildConfigField("String", "APP_PRODUCT", "\"POS\"")
        }
        create("user") {
            dimension = "product"
            applicationId = "org.bhargav.jansho.user"
            resValue("string", "app_name", "Jansho")
            buildConfigField("String", "APP_PRODUCT", "\"USER\"")
        }
        create("delivery") {
            dimension = "product"
            applicationId = "org.bhargav.jansho.delivery"
            resValue("string", "app_name", "Jansho Partner")
            buildConfigField("String", "APP_PRODUCT", "\"DELIVERY\"")
        }
    }
    val signingProps = Properties().apply {
        listOf(
            rootProject.file("local.properties"),
            file("keystore.properties"),
            rootProject.file("keystore.properties"),
        ).filter { it.exists() }.forEach { source ->
            source.inputStream().use { load(it) }
        }
    }
    fun signingValue(envName: String, vararg propertyKeys: String): String? {
        System.getenv(envName)?.takeIf { it.isNotBlank() }?.let { return it }
        propertyKeys.forEach { key ->
            (project.findProperty(key) as String?)?.takeIf { it.isNotBlank() }?.let { return it }
            signingProps.getProperty(key)?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return null
    }
    val defaultKeystore = file("jansho.jks").takeIf { it.exists() }
    val keystorePath = signingValue("ANDROID_KEYSTORE_FILE", "ANDROID_KEYSTORE_FILE", "storeFile")
        ?: defaultKeystore?.absolutePath
    val keystorePassword = signingValue("ANDROID_KEYSTORE_PASSWORD", "ANDROID_KEYSTORE_PASSWORD", "storePassword")
    val keyAlias = signingValue("ANDROID_KEY_ALIAS", "ANDROID_KEY_ALIAS", "keyAlias") ?: "jansho"
    val keyPassword = signingValue("ANDROID_KEY_PASSWORD", "ANDROID_KEY_PASSWORD", "keyPassword")
        ?: keystorePassword
    val hasReleaseSigning =
        !keystorePath.isNullOrBlank() &&
            file(keystorePath!!).isFile &&
            !keystorePassword.isNullOrBlank() &&
            keyAlias.isNotBlank() &&
            !keyPassword.isNullOrBlank()
    if (!hasReleaseSigning) {
        logger.warn(
            "Android Studio Run will use the debug keystore (Firebase OTP needs jansho.jks). " +
                "Add ANDROID_KEYSTORE_PASSWORD / ANDROID_KEY_PASSWORD to local.properties or androidApp/keystore.properties.",
        )
    }
    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystorePath!!)
                storePassword = keystorePassword
                this.keyAlias = keyAlias
                this.keyPassword = keyPassword
            }
        }
    }
    buildTypes {
        debug {
            // Sign debug the same as release so Android Studio Run matches Firebase SHA fingerprints.
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    lint {
        // lintVital adds minutes per release APK on CI; run lint locally instead.
        checkReleaseBuilds = !providers.environmentVariable("CI").isPresent
    }
}

// Dev is the default track. These names build that track so assembleUserRelease
// is not split between assembleDevUserRelease and assembleProdUserRelease.
listOf("Pos", "User", "Delivery").forEach { product ->
    listOf("Debug", "Release").forEach { buildType ->
        tasks.register("assemble$product$buildType") {
            group = "build"
            dependsOn("assembleDev$product$buildType")
        }
    }
}

