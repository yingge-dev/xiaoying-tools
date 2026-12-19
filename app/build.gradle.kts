plugins { id("com.android.application") }

val signingEnvNames = listOf(
    "ANDROID_KEYSTORE_PATH",
    "ANDROID_STORE_PASSWORD",
    "ANDROID_KEY_ALIAS",
    "ANDROID_KEY_PASSWORD",
)
val signingEnv = signingEnvNames.associateWith { name ->
    providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() }
}
val releaseSigningEnabled = signingEnv.values.any { it != null }
check(!releaseSigningEnabled || signingEnv.values.all { it != null }) {
    "Release signing requires all of: ${signingEnvNames.joinToString()}"
}

android {
    namespace = "cn.xiaoying.tools"
    compileSdk = 35
    defaultConfig {
        applicationId = "cn.xiaoying.tools"
        minSdk = 31
        targetSdk = 35
        versionCode = 16
        versionName = "1.4.5"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    signingConfigs {
        if (releaseSigningEnabled) {
            create("release") {
                storeFile = file(signingEnv.getValue("ANDROID_KEYSTORE_PATH")!!)
                storePassword = signingEnv.getValue("ANDROID_STORE_PASSWORD")
                keyAlias = signingEnv.getValue("ANDROID_KEY_ALIAS")
                keyPassword = signingEnv.getValue("ANDROID_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (releaseSigningEnabled) signingConfig = signingConfigs.getByName("release")
        }
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
