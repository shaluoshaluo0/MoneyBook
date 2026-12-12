# 开发进度

## 已完成

- 阶段一：Gradle Kotlin DSL 工程、Compose 五项导航占位页、Room 四类实体和基础 DAO、schema 输出路径、基础金额测试、中文项目文档；Java/Kotlin target 明确设为 17，并声明 Coroutines Android 依赖。
- 添加 Gradle 官方 8.9 Wrapper JAR/脚本和分发配置。
- GitHub Actions 配置 JDK 17、Android SDK 35、单元测试、Lint、Debug APK 构建及三类 Artifact。
- 增强 `.gitignore`，加入发布确认清单。Git 2.56.1 已安装，本地 `main` 分支和 `origin` 已配置；首个本地提交为 `ee7dd15e4c89d7bb9be7c79fd9569f16be078fdf`。
- Manifest 无 INTERNET 权限。

## 未完成

- 本地 Java/JDK 环境仍缺失，无法本机运行 Gradle；CI 已验证测试、Lint、Debug APK 构建和 Artifact 上传。
- 阶段二至六业务功能；DAO 以外的 Repository、业务逻辑、外键和 Room migration。

## 已知问题

- 本机缺少 Java/JDK，`gradlew.bat testDebugUnitTest lintDebug assembleDebug` 因 `JAVA_HOME` 未设置且找不到 `java` 而退出码 1；本轮未能运行测试、Lint 或生成 APK。
- Actions 第 3 次运行在 Android SDK 初始化失败：`setup-android@v3` 默认调用已不可安装的 `sdkmanager tools`。已按 action 文档设置 `packages: ''`，后续单独安装 Android 35 平台和 Build Tools 35.0.0。
- Room schema 生成、依赖解析和工作流 action 实际执行尚待首次 CI 验证。

## 测试结果

- 已编写 1 个 JVM 金额整数最小单位基础测试；未执行，不能标记通过。
- GitHub Actions 第 4 次运行（提交 `d382d77b501dc284c6714de435bf6f190bd2cde0`，run ID `48970747868`）成功：Wrapper 校验、SDK 初始化、SDK 安装、`testDebugUnitTest`、`lintDebug`、`assembleDebug` 均通过。
- Debug APK Artifact `moneybook-debug-apk` 已生成（Artifact ID `16615955261`，约 9.2 MB，有效期至 2027-03-12）；测试报告和 Lint 报告 Artifact 也已上传。尚未在设备上安装运行。

## 下一阶段任务

- 连接 GitHub 状态查询能力后检查 Actions，审阅测试、Lint、构建结果并获取 Debug APK；如 CI 失败则修复并复验。
- 所有第一阶段质量门槛完成后，再决定是否进入第二阶段。
