import java.util.zip.ZipInputStream
import org.gradle.api.artifacts.component.ModuleComponentIdentifier

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// 仅正式变体收集运行时实际解析到的许可，不打包 Gradle 缓存或本机路径。
abstract class ReleaseNotices : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val documents: ConfigurableFileCollection
    @get:InputFiles @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val upstream: ConfigurableFileCollection
    @get:InputFiles @get:PathSensitive(PathSensitivity.NONE)
    abstract val archives: ConfigurableFileCollection
    @get:Input abstract val coordinates: ListProperty<String>
    @get:OutputDirectory abstract val output: DirectoryProperty

    private fun collect(stream: java.io.InputStream, texts: MutableSet<String>, nested: Boolean = false) {
        ZipInputStream(stream.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.substringAfterLast('/')
                if (!entry.isDirectory && name.matches(Regex("(?i)(LICENSE|NOTICE|COPYING|AL2[.]0|LGPL2[.]1)([._-].*)?"))) {
                    val text = zip.readBytes().toString(Charsets.UTF_8).trim()
                    if (text.isNotEmpty()) texts.add(text)
                } else if (!nested && name.endsWith(".jar")) {
                    collect(zip.readBytes().inputStream(), texts, true)
                }
            }
        }
    }

    @TaskAction fun generate() {
        val dir = output.get().dir("licenses").asFile
        dir.mkdirs()
        documents.forEach { it.copyTo(dir.resolve(it.name), overwrite = true) }
        val items = coordinates.get()
        check(items.isNotEmpty())
        dir.resolve("runtime.txt").writeText(items.joinToString("\n", postfix = "\n"))
        val texts = sortedSetOf<String>()
        val libraries = archives.files.filter { it.extension in setOf("jar", "aar") }
        check(libraries.isNotEmpty()) { "未解析到正式运行时构件" }
        libraries.forEach { collect(it.inputStream(), texts) }
        logger.lifecycle("运行时归档数 {}，归档内独立授权文本数 {}", libraries.size, texts.size)
        // 发布构件可能不携带原文，始终附上已核对的上游授权并保留额外声明。
        upstream.files.forEach { file ->
            val license = file.readText().trim()
            check("END OF TERMS AND CONDITIONS" in license)
            texts.add(file.name + "\n\n" + license)
        }
        dir.resolve("upstream.txt").writeText(texts.joinToString("\n\n"))
    }
}

// 相邻两个开发版本用于验证同签名覆盖安装。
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
        val runtime = configurations.getByName("releaseRuntimeClasspath")
        val runtimeFiles = providers.provider { runtime.resolvedConfiguration.resolvedArtifacts.map { it.file } }
        val modules = providers.provider {
            runtime.incoming.resolutionResult.allComponents.mapNotNull { component ->
                (component.id as? ModuleComponentIdentifier)?.let { "${it.group}:${it.module}:${it.version}" }
            }.distinct().sorted()
        }
        val notices = tasks.register<ReleaseNotices>("generateReleaseNotices") {
            documents.from(listOf("LICENSE", "NOTICE", "ASSETS_LICENSE.md", "THIRD_PARTY_NOTICES.md",
                "docs/DEPENDENCY_LICENSES.md").map { rootProject.file(it) })
            upstream.from(rootProject.fileTree("licenses") { include("*.txt") })
            archives.from(runtimeFiles)
            coordinates.set(modules)
        }
        variant.sources.assets!!.addGeneratedSourceDirectory(notices, ReleaseNotices::output)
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
