# 依赖许可证核对表

本表按项目版本目录、构建脚本及本机 1.0.0 候选包的版本标记核对公开 POM。点击坐标查看元数据。Compose 未单列版本的组件按 2024.12.01 BOM 查询。直接声明含仅测试和仅编译依赖。相同组件只列一次。

混淆映射中的包名不能证明具体构件版本。标记为“版本仅供比对”的行只说明对应版本的许可，不能用于证明实际解析版本。候选包的 arch.core 运行时标记是构建表达式，未解析出版本。多平台组件的 Android 变体、经裁剪的传递依赖和上游归属声明还需与最终 Release 依赖图及对应构件逐一核对。

| 组件 | 查询版本 | 上游许可声明 | 依据 |
|---|---|---|---|
| [androidx.activity:activity](https://dl.google.com/dl/android/maven2/androidx/activity/activity/1.9.3/activity-1.9.3.pom) | 1.9.3 | Apache-2.0 | 包内版本标记 |
| [androidx.activity:activity-compose](https://dl.google.com/dl/android/maven2/androidx/activity/activity-compose/1.9.3/activity-compose-1.9.3.pom) | 1.9.3 | Apache-2.0 | 直接声明 |
| [androidx.activity:activity-ktx](https://dl.google.com/dl/android/maven2/androidx/activity/activity-ktx/1.9.3/activity-ktx-1.9.3.pom) | 1.9.3 | Apache-2.0 | 包内版本标记 |
| [androidx.annotation:annotation-experimental](https://dl.google.com/dl/android/maven2/androidx/annotation/annotation-experimental/1.4.1/annotation-experimental-1.4.1.pom) | 1.4.1 | Apache-2.0 | 包内版本标记 |
| [androidx.annotation:annotation-jvm](https://dl.google.com/dl/android/maven2/androidx/annotation/annotation-jvm/1.8.0/annotation-jvm-1.8.0.pom) | 1.8.0 | Apache-2.0 | 映射命中包族，版本仅供比对 |
| [androidx.arch.core:core-common](https://dl.google.com/dl/android/maven2/androidx/arch/core/core-common/2.2.0/core-common-2.2.0.pom) | 2.2.0 | Apache-2.0 | 映射命中包族，版本仅供比对 |
| [androidx.arch.core:core-runtime](https://dl.google.com/dl/android/maven2/androidx/arch/core/core-runtime/2.2.0/core-runtime-2.2.0.pom) | 2.2.0 | Apache-2.0 | 映射命中包族，版本仅供比对 |
| [androidx.autofill:autofill](https://dl.google.com/dl/android/maven2/androidx/autofill/autofill/1.0.0/autofill-1.0.0.pom) | 1.0.0 | Apache-2.0 | 包内版本标记 |
| [androidx.collection:collection-jvm](https://dl.google.com/dl/android/maven2/androidx/collection/collection-jvm/1.4.4/collection-jvm-1.4.4.pom) | 1.4.4 | Apache-2.0 | 映射命中包族，版本仅供比对 |
| [androidx.compose.animation:animation](https://dl.google.com/dl/android/maven2/androidx/compose/animation/animation/1.7.6/animation-1.7.6.pom) | 1.7.6 | Apache-2.0 | 包内版本标记 |
| [androidx.compose.animation:animation-core](https://dl.google.com/dl/android/maven2/androidx/compose/animation/animation-core/1.7.6/animation-core-1.7.6.pom) | 1.7.6 | Apache-2.0 | 包内版本标记 |
| [androidx.compose.foundation:foundation](https://dl.google.com/dl/android/maven2/androidx/compose/foundation/foundation/1.7.6/foundation-1.7.6.pom) | 1.7.6 | Apache-2.0 | 包内版本标记 |
| [androidx.compose.foundation:foundation-layout](https://dl.google.com/dl/android/maven2/androidx/compose/foundation/foundation-layout/1.7.6/foundation-layout-1.7.6.pom) | 1.7.6 | Apache-2.0 | 包内版本标记 |
| [androidx.compose.material3:material3](https://dl.google.com/dl/android/maven2/androidx/compose/material3/material3/1.3.1/material3-1.3.1.pom) | 1.3.1 | Apache-2.0 | 直接声明 |
| [androidx.compose.material:material-icons-core](https://dl.google.com/dl/android/maven2/androidx/compose/material/material-icons-core/1.7.6/material-icons-core-1.7.6.pom) | 1.7.6 | Apache-2.0 | 包内版本标记 |
| [androidx.compose.material:material-icons-extended](https://dl.google.com/dl/android/maven2/androidx/compose/material/material-icons-extended/1.7.6/material-icons-extended-1.7.6.pom) | 1.7.6 | Apache-2.0 | 直接声明 |
| [androidx.compose.material:material-ripple](https://dl.google.com/dl/android/maven2/androidx/compose/material/material-ripple/1.7.6/material-ripple-1.7.6.pom) | 1.7.6 | Apache-2.0 | 包内版本标记 |
| [androidx.compose.runtime:runtime](https://dl.google.com/dl/android/maven2/androidx/compose/runtime/runtime/1.7.6/runtime-1.7.6.pom) | 1.7.6 | Apache-2.0 | 包内版本标记 |
| [androidx.compose.runtime:runtime-saveable](https://dl.google.com/dl/android/maven2/androidx/compose/runtime/runtime-saveable/1.7.6/runtime-saveable-1.7.6.pom) | 1.7.6 | Apache-2.0 | 包内版本标记 |
| [androidx.compose.ui:ui](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui/1.7.6/ui-1.7.6.pom) | 1.7.6 | Apache-2.0 | 直接声明 |
| [androidx.compose.ui:ui-geometry](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-geometry/1.7.6/ui-geometry-1.7.6.pom) | 1.7.6 | Apache-2.0 | 包内版本标记 |
| [androidx.compose.ui:ui-graphics](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-graphics/1.7.6/ui-graphics-1.7.6.pom) | 1.7.6 | Apache-2.0 | 包内版本标记 |
| [androidx.compose.ui:ui-test-junit4](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-test-junit4/1.7.6/ui-test-junit4-1.7.6.pom) | 1.7.6 | Apache-2.0 | 直接声明 |
| [androidx.compose.ui:ui-test-manifest](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-test-manifest/1.7.6/ui-test-manifest-1.7.6.pom) | 1.7.6 | Apache-2.0 | 构建或调试 |
| [androidx.compose.ui:ui-text](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-text/1.7.6/ui-text-1.7.6.pom) | 1.7.6 | Apache-2.0 | 包内版本标记 |
| [androidx.compose.ui:ui-tooling](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-tooling/1.7.6/ui-tooling-1.7.6.pom) | 1.7.6 | Apache-2.0 | 直接声明 |
| [androidx.compose.ui:ui-tooling-preview](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-tooling-preview/1.7.6/ui-tooling-preview-1.7.6.pom) | 1.7.6 | Apache-2.0 | 直接声明 |
| [androidx.compose.ui:ui-unit](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-unit/1.7.6/ui-unit-1.7.6.pom) | 1.7.6 | Apache-2.0 | 包内版本标记 |
| [androidx.compose.ui:ui-util](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-util/1.7.6/ui-util-1.7.6.pom) | 1.7.6 | Apache-2.0 | 包内版本标记 |
| [androidx.compose:compose-bom](https://dl.google.com/dl/android/maven2/androidx/compose/compose-bom/2024.12.01/compose-bom-2024.12.01.pom) | 2024.12.01 | Apache-2.0 | 直接声明 |
| [androidx.concurrent:concurrent-futures](https://dl.google.com/dl/android/maven2/androidx/concurrent/concurrent-futures/1.1.0/concurrent-futures-1.1.0.pom) | 1.1.0 | Apache-2.0 | 映射命中包族，版本仅供比对 |
| [androidx.core:core](https://dl.google.com/dl/android/maven2/androidx/core/core/1.13.1/core-1.13.1.pom) | 1.13.1 | Apache-2.0 | 包内版本标记 |
| [androidx.core:core-ktx](https://dl.google.com/dl/android/maven2/androidx/core/core-ktx/1.13.1/core-ktx-1.13.1.pom) | 1.13.1 | Apache-2.0 | 包内版本标记 |
| [androidx.customview:customview-poolingcontainer](https://dl.google.com/dl/android/maven2/androidx/customview/customview-poolingcontainer/1.0.0/customview-poolingcontainer-1.0.0.pom) | 1.0.0 | Apache-2.0 | 包内版本标记 |
| [androidx.emoji2:emoji2](https://dl.google.com/dl/android/maven2/androidx/emoji2/emoji2/1.3.0/emoji2-1.3.0.pom) | 1.3.0 | Apache-2.0 | 包内版本标记 |
| [androidx.graphics:graphics-path](https://dl.google.com/dl/android/maven2/androidx/graphics/graphics-path/1.0.1/graphics-path-1.0.1.pom) | 1.0.1 | Apache-2.0 | 包内版本标记 |
| [androidx.interpolator:interpolator](https://dl.google.com/dl/android/maven2/androidx/interpolator/interpolator/1.0.0/interpolator-1.0.0.pom) | 1.0.0 | Apache-2.0 | 包内版本标记 |
| [androidx.lifecycle:lifecycle-livedata-core](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-livedata-core/2.8.7/lifecycle-livedata-core-2.8.7.pom) | 2.8.7 | Apache-2.0 | 包内版本标记 |
| [androidx.lifecycle:lifecycle-process](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-process/2.8.7/lifecycle-process-2.8.7.pom) | 2.8.7 | Apache-2.0 | 包内版本标记 |
| [androidx.lifecycle:lifecycle-runtime](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-runtime/2.8.7/lifecycle-runtime-2.8.7.pom) | 2.8.7 | Apache-2.0 | 包内版本标记 |
| [androidx.lifecycle:lifecycle-runtime-compose](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-runtime-compose/2.8.7/lifecycle-runtime-compose-2.8.7.pom) | 2.8.7 | Apache-2.0 | 直接声明 |
| [androidx.lifecycle:lifecycle-runtime-ktx](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-runtime-ktx/2.8.7/lifecycle-runtime-ktx-2.8.7.pom) | 2.8.7 | Apache-2.0 | 包内版本标记 |
| [androidx.lifecycle:lifecycle-viewmodel](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-viewmodel/2.8.7/lifecycle-viewmodel-2.8.7.pom) | 2.8.7 | Apache-2.0 | 包内版本标记 |
| [androidx.lifecycle:lifecycle-viewmodel-compose](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-viewmodel-compose/2.8.7/lifecycle-viewmodel-compose-2.8.7.pom) | 2.8.7 | Apache-2.0 | 直接声明 |
| [androidx.lifecycle:lifecycle-viewmodel-ktx](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-viewmodel-ktx/2.8.7/lifecycle-viewmodel-ktx-2.8.7.pom) | 2.8.7 | Apache-2.0 | 包内版本标记 |
| [androidx.lifecycle:lifecycle-viewmodel-savedstate](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-viewmodel-savedstate/2.8.7/lifecycle-viewmodel-savedstate-2.8.7.pom) | 2.8.7 | Apache-2.0 | 包内版本标记 |
| [androidx.profileinstaller:profileinstaller](https://dl.google.com/dl/android/maven2/androidx/profileinstaller/profileinstaller/1.3.1/profileinstaller-1.3.1.pom) | 1.3.1 | Apache-2.0 | 包内版本标记 |
| [androidx.room:room-compiler](https://dl.google.com/dl/android/maven2/androidx/room/room-compiler/2.6.1/room-compiler-2.6.1.pom) | 2.6.1 | Apache-2.0, BSD licence | 直接声明 |
| [androidx.room:room-ktx](https://dl.google.com/dl/android/maven2/androidx/room/room-ktx/2.6.1/room-ktx-2.6.1.pom) | 2.6.1 | Apache-2.0 | 直接声明 |
| [androidx.room:room-runtime](https://dl.google.com/dl/android/maven2/androidx/room/room-runtime/2.6.1/room-runtime-2.6.1.pom) | 2.6.1 | Apache-2.0 | 直接声明 |
| [androidx.savedstate:savedstate](https://dl.google.com/dl/android/maven2/androidx/savedstate/savedstate/1.2.1/savedstate-1.2.1.pom) | 1.2.1 | Apache-2.0 | 包内版本标记 |
| [androidx.savedstate:savedstate-ktx](https://dl.google.com/dl/android/maven2/androidx/savedstate/savedstate-ktx/1.2.1/savedstate-ktx-1.2.1.pom) | 1.2.1 | Apache-2.0 | 包内版本标记 |
| [androidx.sqlite:sqlite](https://dl.google.com/dl/android/maven2/androidx/sqlite/sqlite/2.4.0/sqlite-2.4.0.pom) | 2.4.0 | Apache-2.0 | 包内版本标记 |
| [androidx.sqlite:sqlite-framework](https://dl.google.com/dl/android/maven2/androidx/sqlite/sqlite-framework/2.4.0/sqlite-framework-2.4.0.pom) | 2.4.0 | Apache-2.0 | 包内版本标记 |
| [androidx.startup:startup-runtime](https://dl.google.com/dl/android/maven2/androidx/startup/startup-runtime/1.1.1/startup-runtime-1.1.1.pom) | 1.1.1 | Apache-2.0 | 包内版本标记 |
| [androidx.test.espresso:espresso-core](https://dl.google.com/dl/android/maven2/androidx/test/espresso/espresso-core/3.6.1/espresso-core-3.6.1.pom) | 3.6.1 | Apache-2.0 | 直接声明 |
| [androidx.test.ext:junit](https://dl.google.com/dl/android/maven2/androidx/test/ext/junit/1.2.1/junit-1.2.1.pom) | 1.2.1 | Apache-2.0 | 直接声明 |
| [androidx.test:core-ktx](https://dl.google.com/dl/android/maven2/androidx/test/core-ktx/1.6.1/core-ktx-1.6.1.pom) | 1.6.1 | Apache-2.0 | 直接声明 |
| [androidx.tracing:tracing](https://dl.google.com/dl/android/maven2/androidx/tracing/tracing/1.0.0/tracing-1.0.0.pom) | 1.0.0 | Apache-2.0 | 包内版本标记 |
| [androidx.versionedparcelable:versionedparcelable](https://dl.google.com/dl/android/maven2/androidx/versionedparcelable/versionedparcelable/1.1.1/versionedparcelable-1.1.1.pom) | 1.1.1 | Apache-2.0 | 包内版本标记 |
| [com.android.tools.build:gradle](https://dl.google.com/dl/android/maven2/com/android/tools/build/gradle/8.7.3/gradle-8.7.3.pom) | 8.7.3 | Apache-2.0 | 构建或调试 |
| [com.google.devtools.ksp:symbol-processing-gradle-plugin](https://repo.maven.apache.org/maven2/com/google/devtools/ksp/symbol-processing-gradle-plugin/2.0.21-1.0.28/symbol-processing-gradle-plugin-2.0.21-1.0.28.pom) | 2.0.21-1.0.28 | Apache-2.0 | 构建或调试 |
| [junit:junit](https://repo.maven.apache.org/maven2/junit/junit/4.13.2/junit-4.13.2.pom) | 4.13.2 | Eclipse Public License 1.0 | 直接声明 |
| [org.jetbrains.kotlin:compose-compiler-gradle-plugin](https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/compose-compiler-gradle-plugin/2.0.21/compose-compiler-gradle-plugin-2.0.21.pom) | 2.0.21 | The Apache License, Version 2.0 | 构建或调试 |
| [org.jetbrains.kotlin:kotlin-gradle-plugin](https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugin/2.0.21/kotlin-gradle-plugin-2.0.21.pom) | 2.0.21 | The Apache License, Version 2.0 | 构建或调试 |
| [org.jetbrains.kotlin:kotlin-stdlib](https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/2.0.21/kotlin-stdlib-2.0.21.pom) | 2.0.21 | The Apache License, Version 2.0 | 映射命中包族，版本仅供比对 |
| [org.jetbrains.kotlinx:kotlinx-coroutines-android](https://repo.maven.apache.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-android/1.9.0/kotlinx-coroutines-android-1.9.0.pom) | 1.9.0 | Apache-2.0 | 直接声明 |
| [org.jetbrains.kotlinx:kotlinx-coroutines-core](https://repo.maven.apache.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-core/1.9.0/kotlinx-coroutines-core-1.9.0.pom) | 1.9.0 | Apache-2.0 | 包内版本标记 |

## 运行时传递关系复核

从上表中候选包可识别的运行时组件及项目 Kotlin 基线出发，沿 Google Maven 和 Maven Central 的 Java 运行时变体及平台重定向追踪。没有适用变体时回查 POM，排除测试、仅编译和可选声明。下表只列扩展核查项，可能包含多平台重定向、同一库的不同坐标、受约束替换的旧依赖或最终未打包的组件。

同一坐标优先保留已知基线，其余按检出的较高数字版本核对许可。未执行 Gradle 解析，无法复现全部排除、能力替换及版本约束。表中版本是公开元数据核查对象，不是最终锁文件。上表“版本仅供比对”与此处不同版本的条目须以最终构建报告为准。

| 扩展组件 | 比对版本 | 许可 | 继续追踪依据 |
|---|---|---|---|
| [androidx.annotation:annotation](https://dl.google.com/dl/android/maven2/androidx/annotation/annotation/1.8.1/annotation-1.8.1.pom) | 1.8.1 | Apache-2.0 | 运行时变体 |
| [androidx.annotation:annotation-jvm](https://dl.google.com/dl/android/maven2/androidx/annotation/annotation-jvm/1.8.1/annotation-jvm-1.8.1.pom) | 1.8.1 | Apache-2.0 | 运行时变体 |
| [androidx.arch.core:core-common](https://dl.google.com/dl/android/maven2/androidx/arch/core/core-common/2.2.0/core-common-2.2.0.pom) | 2.2.0 | Apache-2.0 | 运行时变体 |
| [androidx.arch.core:core-runtime](https://dl.google.com/dl/android/maven2/androidx/arch/core/core-runtime/2.2.0/core-runtime-2.2.0.pom) | 2.2.0 | Apache-2.0 | 运行时变体 |
| [androidx.collection:collection](https://dl.google.com/dl/android/maven2/androidx/collection/collection/1.4.4/collection-1.4.4.pom) | 1.4.4 | Apache-2.0 | 运行时变体 |
| [androidx.collection:collection-jvm](https://dl.google.com/dl/android/maven2/androidx/collection/collection-jvm/1.4.4/collection-jvm-1.4.4.pom) | 1.4.4 | Apache-2.0 | 运行时变体 |
| [androidx.collection:collection-ktx](https://dl.google.com/dl/android/maven2/androidx/collection/collection-ktx/1.4.4/collection-ktx-1.4.4.pom) | 1.4.4 | Apache-2.0 | Release 实际解析及上游 POM |
| [androidx.compose.animation:animation-android](https://dl.google.com/dl/android/maven2/androidx/compose/animation/animation-android/1.7.6/animation-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.compose.animation:animation-core-android](https://dl.google.com/dl/android/maven2/androidx/compose/animation/animation-core-android/1.7.6/animation-core-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.compose.foundation:foundation-android](https://dl.google.com/dl/android/maven2/androidx/compose/foundation/foundation-android/1.7.6/foundation-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.compose.foundation:foundation-layout-android](https://dl.google.com/dl/android/maven2/androidx/compose/foundation/foundation-layout-android/1.7.6/foundation-layout-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.compose.material3:material3-android](https://dl.google.com/dl/android/maven2/androidx/compose/material3/material3-android/1.3.1/material3-android-1.3.1.pom) | 1.3.1 | Apache-2.0 | 运行时变体 |
| [androidx.compose.material:material-icons-core-android](https://dl.google.com/dl/android/maven2/androidx/compose/material/material-icons-core-android/1.7.6/material-icons-core-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.compose.material:material-icons-extended-android](https://dl.google.com/dl/android/maven2/androidx/compose/material/material-icons-extended-android/1.7.6/material-icons-extended-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.compose.material:material-ripple-android](https://dl.google.com/dl/android/maven2/androidx/compose/material/material-ripple-android/1.7.6/material-ripple-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.compose.runtime:runtime-android](https://dl.google.com/dl/android/maven2/androidx/compose/runtime/runtime-android/1.7.6/runtime-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.compose.runtime:runtime-saveable-android](https://dl.google.com/dl/android/maven2/androidx/compose/runtime/runtime-saveable-android/1.7.6/runtime-saveable-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.compose.ui:ui-android](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-android/1.7.6/ui-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.compose.ui:ui-geometry-android](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-geometry-android/1.7.6/ui-geometry-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.compose.ui:ui-graphics-android](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-graphics-android/1.7.6/ui-graphics-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.compose.ui:ui-text-android](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-text-android/1.7.6/ui-text-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.compose.ui:ui-tooling-preview-android](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-tooling-preview-android/1.7.6/ui-tooling-preview-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.compose.ui:ui-unit-android](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-unit-android/1.7.6/ui-unit-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.compose.ui:ui-util-android](https://dl.google.com/dl/android/maven2/androidx/compose/ui/ui-util-android/1.7.6/ui-util-android-1.7.6.pom) | 1.7.6 | Apache-2.0 | 运行时变体 |
| [androidx.concurrent:concurrent-futures](https://dl.google.com/dl/android/maven2/androidx/concurrent/concurrent-futures/1.1.0/concurrent-futures-1.1.0.pom) | 1.1.0 | Apache-2.0 | 运行时变体 |
| [androidx.concurrent:concurrent-futures-ktx](https://dl.google.com/dl/android/maven2/androidx/concurrent/concurrent-futures-ktx/1.1.0/concurrent-futures-ktx-1.1.0.pom) | 1.1.0 | Apache-2.0 | 运行时变体 |
| [androidx.lifecycle:lifecycle-common](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-common/2.8.7/lifecycle-common-2.8.7.pom) | 2.8.7 | Apache-2.0 | 运行时变体 |
| [androidx.lifecycle:lifecycle-common-java8](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-common-java8/2.8.7/lifecycle-common-java8-2.8.7.pom) | 2.8.7 | Apache-2.0 | Release 实际解析及上游 POM |
| [androidx.lifecycle:lifecycle-common-jvm](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-common-jvm/2.8.7/lifecycle-common-jvm-2.8.7.pom) | 2.8.7 | Apache-2.0 | 运行时变体 |
| [androidx.lifecycle:lifecycle-runtime-android](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-runtime-android/2.8.7/lifecycle-runtime-android-2.8.7.pom) | 2.8.7 | Apache-2.0 | 运行时变体 |
| [androidx.lifecycle:lifecycle-runtime-compose-android](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-runtime-compose-android/2.8.7/lifecycle-runtime-compose-android-2.8.7.pom) | 2.8.7 | Apache-2.0 | 运行时变体 |
| [androidx.lifecycle:lifecycle-runtime-ktx-android](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-runtime-ktx-android/2.8.7/lifecycle-runtime-ktx-android-2.8.7.pom) | 2.8.7 | Apache-2.0 | 运行时变体 |
| [androidx.lifecycle:lifecycle-viewmodel-android](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-viewmodel-android/2.8.7/lifecycle-viewmodel-android-2.8.7.pom) | 2.8.7 | Apache-2.0 | 运行时变体 |
| [androidx.lifecycle:lifecycle-viewmodel-compose-android](https://dl.google.com/dl/android/maven2/androidx/lifecycle/lifecycle-viewmodel-compose-android/2.8.7/lifecycle-viewmodel-compose-android-2.8.7.pom) | 2.8.7 | Apache-2.0 | 运行时变体 |
| [androidx.room:room-common](https://dl.google.com/dl/android/maven2/androidx/room/room-common/2.6.1/room-common-2.6.1.pom) | 2.6.1 | Apache-2.0 | 运行时变体 |
| [androidx.test:core](https://dl.google.com/dl/android/maven2/androidx/test/core/1.6.1/core-1.6.1.pom) | 1.6.1 | Apache-2.0 | POM |
| [androidx.test:monitor](https://dl.google.com/dl/android/maven2/androidx/test/monitor/1.7.1/monitor-1.7.1.pom) | 1.7.1 | Apache-2.0 | POM |
| [com.google.guava:listenablefuture](https://repo.maven.apache.org/maven2/com/google/guava/listenablefuture/1.0/listenablefuture-1.0.pom) | 1.0 | [Apache-2.0，继承父 POM](https://repo.maven.apache.org/maven2/com/google/guava/guava-parent/26.0-android/guava-parent-26.0-android.pom) | POM |
| [org.jetbrains.kotlin:kotlin-stdlib-common](https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-stdlib-common/2.0.21/kotlin-stdlib-common-2.0.21.pom) | 2.0.21 | Apache-2.0 | Release 实际解析及上游 POM |
| [org.jetbrains.kotlin:kotlin-stdlib-jdk7](https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-stdlib-jdk7/1.8.22/kotlin-stdlib-jdk7-1.8.22.pom) | 1.8.22 | Apache-2.0 | POM |
| [org.jetbrains.kotlin:kotlin-stdlib-jdk8](https://repo.maven.apache.org/maven2/org/jetbrains/kotlin/kotlin-stdlib-jdk8/1.8.22/kotlin-stdlib-jdk8-1.8.22.pom) | 1.8.22 | Apache-2.0 | POM |
| [org.jetbrains.kotlinx:kotlinx-coroutines-bom](https://repo.maven.apache.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-bom/1.9.0/kotlinx-coroutines-bom-1.9.0.pom) | 1.9.0 | Apache-2.0 | POM |
| [org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm](https://repo.maven.apache.org/maven2/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.9.0/kotlinx-coroutines-core-jvm-1.9.0.pom) | 1.9.0 | Apache-2.0 | 运行时变体 |
| [org.jetbrains:annotations](https://repo.maven.apache.org/maven2/org/jetbrains/annotations/23.0.0/annotations-23.0.0.pom) | 23.0.0 | Apache-2.0 | POM |
