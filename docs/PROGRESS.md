# 开发进度

## 已完成

- 阶段一：Gradle Kotlin DSL 工程、Compose 五项导航占位页、Room 四类实体和基础 DAO、schema 输出路径、基础金额测试、中文项目文档；Java/Kotlin target 明确设为 17，并声明 Coroutines Android 依赖。
- 添加 Gradle 官方 8.9 Wrapper JAR/脚本和分发配置。
- GitHub Actions 配置 JDK 17、Android SDK 35、单元测试、Lint、Debug APK 构建及三类 Artifact。
- 增强 `.gitignore`，加入发布确认清单。Git 2.56.1 已安装，本地 `main` 分支和 `origin` 已配置；首个本地提交为 `ee7dd15e4c89d7bb9be7c79fd9569f16be078fdf`。
- Manifest 无 INTERNET 权限。

## 未完成

- 修复 Android SDK 初始化工作流并核实后续 CI 的测试、Lint、构建及 Debug APK Artifact。
- 本地/CI 编译、测试和 Lint 运行及结果审核；尚未生成 APK。
- 阶段二至六业务功能；DAO 以外的 Repository、业务逻辑、外键和 Room migration。

## 已知问题

- 本机缺少 Java/JDK，`gradlew.bat testDebugUnitTest lintDebug assembleDebug` 因 `JAVA_HOME` 未设置且找不到 `java` 而退出码 1；本轮未能运行测试、Lint 或生成 APK。
- Actions 第 3 次运行在 Android SDK 初始化失败：`setup-android@v3` 默认调用已不可安装的 `sdkmanager tools`。Wrapper 校验通过；SDK 安装、测试、Lint、APK 构建均跳过。已按 action 文档设置 `packages: ''`，由后续步骤显式安装所需 SDK 包，修复待 CI 验证。
- Room schema 生成、依赖解析和工作流 action 实际执行尚待首次 CI 验证。

## 测试结果

- 已编写 1 个 JVM 金额整数最小单位基础测试；未执行，不能标记通过。
- 尚无编译、Lint、设备运行结果；未生成 APK。

## 下一阶段任务

- 连接 GitHub 状态查询能力后检查 Actions，审阅测试、Lint、构建结果并获取 Debug APK；如 CI 失败则修复并复验。
- 所有第一阶段质量门槛完成后，再决定是否进入第二阶段。
