plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// 相邻两个开发版本用于验证同签名覆盖安装，正式版本需另行确认。
val testVersionCode = providers.gradleProperty("moneybookTestVersionCode").get().toInt()
require(testVersionCode in 2..2_100_000_000)

android {
    namespace = "com.personal.moneybook"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.personal.moneybook"
        minSdk = 26
        targetSdk = 35
        versionCode = testVersionCode
        versionName = "0.1.0-test.$testVersionCode"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    if (providers.gradleProperty("moneybookUnsigned").orNull == "true") {
        buildTypes.getByName("debug").signingConfig = null
    }
    buildTypes.getByName("release") {
        isDebuggable = false
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    packaging { resources.merges += "/META-INF/{AL2.0,LGPL2.1}" }
}

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.applicationId.set("com.silverledger.app")
        variant.outputs.forEach {
            it.versionCode.set(1)
            it.versionName.set("1.0.0")
        }
    }
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.espresso)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.compose.test.junit4)
    // 仪器测试需要 Compose 宿主，固定签名交付包不应暴露预览和测试入口。
    if (providers.gradleProperty("moneybookUnsigned").orNull != "true") {
        debugImplementation(libs.androidx.compose.ui.tooling)
        debugImplementation("androidx.compose.ui:ui-test-manifest")
    }
}
