# test.31 Lint 逐条核对

同一 lintDebug 任务，test.30 共 40 条，test.31 共 38 条，均无错误。按 XML 顺序保留重复报告，依赖提示列出旧版及 Lint 建议版。位置为 test.30，未改动的依赖行沿用。未更改检查配置或基线。

|序号|类型|文件位置|原因及处理|复查|
|---:|---|---|---|---|
|1|ApplySharedPref|LocalBackup.kt 175|恢复后清理本机授权历史。保留同步落盘语义，异步写可能在退出时滞后。现有代码未处理写入失败，需另行设计恢复后提示。|保留|
|2|OldTargetApi|build.gradle.kts 18|目标 35。升级前需验证新系统边到边布局、返回手势、大屏旋转和后台任务，保持本轮对照环境。|保留|
|3|AppBundleLocaleChanges|MainActivity.kt 72|固定简体中文资源环境。当前单语 APK 无商店语言拆分，改用分包前复核。|保留|
|4|AndroidGradlePluginVersion|libs.versions.toml 2|com.android.application 8.7.3 → 9.5.3。AGP 需与 Gradle、JDK、编译 SDK 和 KSP 联测，保留。|保留|
|5|AndroidGradlePluginVersion|libs.versions.toml 2|com.android.application 8.7.3 → 9.5.3。AGP 需与 Gradle、JDK、编译 SDK 和 KSP 联测，保留。|保留|
|6|AndroidGradlePluginVersion|libs.versions.toml 2|com.android.application 8.7.3 → 9.5.3。AGP 需与 Gradle、JDK、编译 SDK 和 KSP 联测，保留。|保留|
|7|GradleDependency|libs.versions.toml 5|androidx.compose:compose-bom 2024.12.01 → 2026.12.00。BOM 会联动组件布局及测量，需重跑截图与帧对照，保留。|保留|
|8|GradleDependency|libs.versions.toml 5|androidx.compose:compose-bom 2024.12.01 → 2026.12.00。BOM 会联动组件布局及测量，需重跑截图与帧对照，保留。|保留|
|9|GradleDependency|libs.versions.toml 5|androidx.compose:compose-bom 2024.12.01 → 2026.12.00。BOM 会联动组件布局及测量，需重跑截图与帧对照，保留。|保留|
|10|GradleDependency|libs.versions.toml 6|androidx.activity:activity-compose 1.9.3 → 1.13.1。需重测系统栏、返回和权限回调，保留。|保留|
|11|GradleDependency|libs.versions.toml 6|androidx.activity:activity-compose 1.9.3 → 1.13.1。需重测系统栏、返回和权限回调，保留。|保留|
|12|GradleDependency|libs.versions.toml 6|androidx.activity:activity-compose 1.9.3 → 1.13.1。需重测系统栏、返回和权限回调，保留。|保留|
|13|GradleDependency|libs.versions.toml 7|androidx.lifecycle:lifecycle-runtime-compose 2.8.7 → 2.11.1。需与 Compose、ViewModel 状态保存及前后台订阅联测，保留。|保留|
|14|GradleDependency|libs.versions.toml 7|androidx.lifecycle:lifecycle-runtime-compose 2.8.7 → 2.11.1。需与 Compose、ViewModel 状态保存及前后台订阅联测，保留。|保留|
|15|GradleDependency|libs.versions.toml 7|androidx.lifecycle:lifecycle-runtime-compose 2.8.7 → 2.11.1。需与 Compose、ViewModel 状态保存及前后台订阅联测，保留。|保留|
|16|GradleDependency|libs.versions.toml 7|androidx.lifecycle:lifecycle-viewmodel-compose 2.8.7 → 2.11.1。需与 Compose、ViewModel 状态保存及前后台订阅联测，保留。|保留|
|17|GradleDependency|libs.versions.toml 7|androidx.lifecycle:lifecycle-viewmodel-compose 2.8.7 → 2.11.1。需与 Compose、ViewModel 状态保存及前后台订阅联测，保留。|保留|
|18|GradleDependency|libs.versions.toml 7|androidx.lifecycle:lifecycle-viewmodel-compose 2.8.7 → 2.11.1。需与 Compose、ViewModel 状态保存及前后台订阅联测，保留。|保留|
|19|GradleDependency|libs.versions.toml 8|androidx.room:room-compiler 2.6.1 → 2.8.5。Room 编译器、运行库及扩展需成组更新并验证迁移、写连接和失效通知，保留。|保留|
|20|GradleDependency|libs.versions.toml 8|androidx.room:room-compiler 2.6.1 → 2.8.5。Room 编译器、运行库及扩展需成组更新并验证迁移、写连接和失效通知，保留。|保留|
|21|GradleDependency|libs.versions.toml 8|androidx.room:room-compiler 2.6.1 → 2.8.5。Room 编译器、运行库及扩展需成组更新并验证迁移、写连接和失效通知，保留。|保留|
|22|GradleDependency|libs.versions.toml 8|androidx.room:room-ktx 2.6.1 → 2.8.5。Room 编译器、运行库及扩展需成组更新并验证迁移、写连接和失效通知，保留。|保留|
|23|GradleDependency|libs.versions.toml 8|androidx.room:room-ktx 2.6.1 → 2.8.5。Room 编译器、运行库及扩展需成组更新并验证迁移、写连接和失效通知，保留。|保留|
|24|GradleDependency|libs.versions.toml 8|androidx.room:room-ktx 2.6.1 → 2.8.5。Room 编译器、运行库及扩展需成组更新并验证迁移、写连接和失效通知，保留。|保留|
|25|GradleDependency|libs.versions.toml 8|androidx.room:room-runtime 2.6.1 → 2.8.5。Room 编译器、运行库及扩展需成组更新并验证迁移、写连接和失效通知，保留。|保留|
|26|GradleDependency|libs.versions.toml 8|androidx.room:room-runtime 2.6.1 → 2.8.5。Room 编译器、运行库及扩展需成组更新并验证迁移、写连接和失效通知，保留。|保留|
|27|GradleDependency|libs.versions.toml 8|androidx.room:room-runtime 2.6.1 → 2.8.5。Room 编译器、运行库及扩展需成组更新并验证迁移、写连接和失效通知，保留。|保留|
|28|GradleDependency|libs.versions.toml 11|androidx.test.espresso:espresso-core 3.6.1 → 3.7.0。与 AndroidX Test 运行器和 Compose 同步机制联测后再升级。|保留|
|29|GradleDependency|libs.versions.toml 11|androidx.test.espresso:espresso-core 3.6.1 → 3.7.0。与 AndroidX Test 运行器和 Compose 同步机制联测后再升级。|保留|
|30|GradleDependency|libs.versions.toml 11|androidx.test.espresso:espresso-core 3.6.1 → 3.7.0。与 AndroidX Test 运行器和 Compose 同步机制联测后再升级。|保留|
|31|GradleDependency|libs.versions.toml 12|androidx.test.ext:junit 1.2.1 → 1.3.0。与测试运行器和 JUnit4 发现机制联合验证后再升级。|保留|
|32|GradleDependency|libs.versions.toml 12|androidx.test.ext:junit 1.2.1 → 1.3.0。与测试运行器和 JUnit4 发现机制联合验证后再升级。|保留|
|33|GradleDependency|libs.versions.toml 12|androidx.test.ext:junit 1.2.1 → 1.3.0。与测试运行器和 JUnit4 发现机制联合验证后再升级。|保留|
|34|GradleDependency|libs.versions.toml 13|androidx.test:core-ktx 1.6.1 → 1.7.0。与测试运行器和 ActivityScenario 生命周期联合验证后再升级。|保留|
|35|GradleDependency|libs.versions.toml 13|androidx.test:core-ktx 1.6.1 → 1.7.0。与测试运行器和 ActivityScenario 生命周期联合验证后再升级。|保留|
|36|GradleDependency|libs.versions.toml 13|androidx.test:core-ktx 1.6.1 → 1.7.0。与测试运行器和 ActivityScenario 生命周期联合验证后再升级。|保留|
|37|DataExtractionRules|AndroidManifest.xml 4|已明确排除云备份和设备迁移各数据域，保留旧系统禁止备份设置。|已消除|
|38|UnusedResources|dragon_portrait.webp |当前界面未引用。按要求保留高清原图。|保留|
|39|MissingApplicationIcon|AndroidManifest.xml 4|正式图标待确认，暂不设置。|保留|
|40|UseTomlInstead|build.gradle.kts 55|Compose 测试依赖已移入版本目录，继续由原 BOM 管理。|已消除|
