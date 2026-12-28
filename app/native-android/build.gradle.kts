plugins {
    id("com.android.application") version "8.12.0"
    id("org.jetbrains.kotlin.android") version "2.2.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.0"
}
val version = (System.getenv("APP_VERSION") ?: "5.0.0").removePrefix("v")
val semver = version.split(".").map { it.toIntOrNull() ?: 0 }
val privateAssets = layout.buildDirectory.dir("generated/study-assets")
val syncStudyAssets by tasks.registering(Sync::class) {
    from("../public/study-data") { into("public/study-data") }
    into(privateAssets)
}
android {
    namespace = "com.diankao.assistant"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.diankao.assistant"
        minSdk = 23
        targetSdk = 35
        versionCode = semver.getOrElse(0){2}*10000 + semver.getOrElse(1){0}*100 + semver.getOrElse(2){0}
        versionName = version
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    val keyPath = System.getenv("ANDROID_KEYSTORE_PATH")
    signingConfigs {
        if (!keyPath.isNullOrBlank()) create("release") {
            storeFile = file(keyPath)
            storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
            keyAlias = System.getenv("ANDROID_KEY_ALIAS")
            keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
            enableV1Signing = true
            enableV2Signing = true
        }
    }
    buildTypes {
        release {
            if (!keyPath.isNullOrBlank()) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"),"proguard-rules.pro")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_21; targetCompatibility = JavaVersion.VERSION_21 }
    buildFeatures { compose = true }
    sourceSets.getByName("main").assets.srcDir(privateAssets)
    packaging { resources.excludes += setOf("META-INF/LICENSE*","META-INF/NOTICE*","META-INF/DEPENDENCIES") }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21) } }
tasks.named("preBuild") { dependsOn(syncStudyAssets) }
dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.07.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.core:core-ktx:1.16.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
}
