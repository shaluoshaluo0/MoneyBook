# 第三方授权声明

本项目自有程序源码适用根目录 [Apache License 2.0](LICENSE)。第三方组件始终适用各自条款。授权信息按 1.0.0 发布准备阶段的版本目录、构建脚本、候选 APK 和混淆映射整理。查阅 [NOTICE](NOTICE)、[逐项坐标及上游 POM](docs/DEPENDENCY_LICENSES.md)和[独立美术资源清单](ASSETS_LICENSE.md)。

## 运行时与资源

| 来源 | 许可及处理 |
|---|---|
| AndroidX，包括 Activity、Compose、Material 3、Material Icons、Lifecycle、Room、SQLite、Core 等 | 已核对的运行时条目声明 Apache 2.0，保留原许可、适用的署名及上游 NOTICE。具体模块和版本见核对表。 |
| [Kotlin](https://github.com/JetBrains/kotlin/tree/v2.0.21/license) | Apache 2.0。Copyright 2010-2024 JetBrains s.r.o. and Kotlin Programming Language contributors. 另保留了上游编译器发行版的 NOTICE，编译器不作为应用运行库交付。 |
| [kotlinx.coroutines 1.9.0](https://github.com/Kotlin/kotlinx.coroutines/tree/1.9.0) | Android、Core 声明 Apache 2.0。 |
| [Tabler Icons 3.34.1](https://github.com/tabler/tabler-icons/tree/v3.34.1) | MIT。Copyright (c) 2020-2024 Paweł Kuna。已转换 100 个 Outline 图标，详见[变更记录](docs/ICONS.md)。[许可全文](app/src/main/assets/Tabler-LICENSE.txt)随源码与候选包保留。 |

## 构建与测试

- Gradle Wrapper 8.9 保留原脚本版权头及 JAR 中的 `META-INF/LICENSE`。构建时取得的 Gradle 完整发行版另有 [Gradle 8.9 许可清单](https://github.com/gradle/gradle/blob/v8.9.0/LICENSE)，不要将全部发行版组件列为 APK 运行库。
- Android Gradle Plugin 8.7.3、Kotlin 与 Compose 编译插件 2.0.21、KSP 2.0.21-1.0.28 的 POM 声明 Apache 2.0。
- [Room Compiler 2.6.1](https://dl.google.com/dl/android/maven2/androidx/room/room-compiler/2.6.1/room-compiler-2.6.1.pom) 同时列出 Apache 2.0 和 [ANTLR 的 BSD 声明](https://www.antlr.org/license.html)。当前只用于 KSP 编译。若分发该工具或其相关代码，须核对实际版本对应的版权、条件及免责条款，不能把两项声明简单当作任选一种。
- [JUnit 4.13.2](https://github.com/junit-team/junit4/blob/r4.13.2/LICENSE-junit.txt) 为 [EPL 1.0](https://www.eclipse.org/legal/epl-v10.html)，仅用于测试。未将其重新许可为 Apache 2.0。若另行分发包含 JUnit 的测试包，应独立核对 EPL 对源码获取、修改及分发的要求。AndroidX 测试库和 Espresso 的已查 POM 声明 Apache 2.0。

## 兼容性和交付边界

Apache 2.0 组件可在保留适用声明并满足[第 4 条](https://www.apache.org/licenses/LICENSE-2.0#redistribution)的情况下与本项目分发。MIT 图标须保留原版权及许可全文。当前依赖用途下未发现要求改变自有源码授权的明确冲突。该判断不覆盖未确认的美术权属、未知传递组件或重新打包的测试工具。

本次核对 18 个版本目录条目、39 个额外包内版本标记对应的模块、5 个构建或调试组件。另有 6 个包族只做了参考版本比对。进一步沿运行时元数据核对了 44 项扩展坐标，其中 Guava listenablefuture 1.0 的许可追溯至 guava-parent 26.0-android。扩展表与前表有重合。POM 不能代替最终解析依赖图或组件实际携带的版权与 NOTICE 文件。

### 正式交付前仍需核对

1. 从与最终产物同一提交的 Release 解析结果核对所有传递依赖、Android 变体、版本替换、内嵌代码及原生库，逐项保留适用的 LICENSE、NOTICE 和修改说明。
2. 第三阶段已配置正式版生成 assets/licenses 目录，纳入根目录许可、声明、依赖清单、运行时坐标和构件中检出的授权文本，保留 assets/Tabler-LICENSE.txt。旧候选 APK 仅确认有 Tabler 许可，不能证明新配置生效。正式交付前仍须复核依赖、条款及实际签名包。
3. 如分发测试工具、测试 APK 或完整构建环境，另行核对该分发范围。项目的程序许可不会替代上游条款。

## 第四阶段上游原文

正式版在扫描运行时 JAR、AAR 和嵌套 JAR 的基础上，将下列原文一并收入 assets/licenses/upstream.txt。对照上游原文逐项检查。AndroidX 为上游仓库公共许可，仍需结合具体构件的额外声明复核。Kotlin 原文与根 LICENSE 相同，单列便于追溯。

- [AndroidX](https://github.com/androidx/androidx/blob/androidx-main/LICENSE.txt) · [本地副本](licenses/androidx.txt)
- [Kotlin 2.0.21](https://github.com/JetBrains/kotlin/blob/v2.0.21/license/LICENSE.txt) · [本地副本](licenses/kotlin-2.0.21.txt)
- [Kotlin 协程 1.9.0](https://github.com/Kotlin/kotlinx.coroutines/blob/1.9.0/LICENSE.txt) · [本地副本](licenses/coroutines-1.9.0.txt)
