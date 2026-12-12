# 开发进度

## 已完成

- 阶段一：Gradle Kotlin DSL 工程、Compose 五项导航占位页、Room 四类实体和基础 DAO、schema 输出路径、基础金额测试、中文项目文档；Java/Kotlin target 明确设为 17，并声明 Coroutines Android 依赖。
- 添加 Gradle 官方 8.9 Wrapper JAR/脚本和分发配置。
- GitHub Actions 配置 JDK 17、Android SDK 35、单元测试、Lint、Debug APK 构建及三类 Artifact。
- 增强 `.gitignore`，加入发布确认清单。Git 2.56.1 已安装，本地 `main` 分支和 `origin` 已配置；首个本地提交为 `ee7dd15e4c89d7bb9be7c79fd9569f16be078fdf`。
- Manifest 无 INTERNET 权限。

## 未完成

- 推送本地提交；远程查询与网络连接恢复后确认远程引用并触发 CI。
- 本地/CI 编译、测试和 Lint 运行及结果审核；尚未生成 APK。
- 阶段二至六业务功能；DAO 以外的 Repository、业务逻辑、外键和 Room migration。

## 已知问题

- 本机缺少 Java/JDK，`gradlew.bat testDebugUnitTest lintDebug assembleDebug` 因 `JAVA_HOME` 未设置且找不到 `java` 而退出码 1；本轮未能运行测试、Lint 或生成 APK。
- 当前执行环境访问 GitHub 时连接重置/超时；用户此前在本机 PowerShell 的 `git ls-remote origin` 成功且无分支/标签。本次远程复核失败，普通推送也因无法连接 GitHub 失败（退出码 1），故不能确认提交已上传。
- Room schema 生成、依赖解析和工作流 action 实际执行尚待首次 CI 验证。

## 测试结果

- 已编写 1 个 JVM 金额整数最小单位基础测试；未执行，不能标记通过。
- 尚无编译、Lint、设备运行结果；未生成 APK。

## 下一阶段任务

- 在网络可用时复核远程引用并以非强制方式推送；检查 Actions，审阅测试、Lint、构建结果并修复第一阶段问题。
- 所有第一阶段质量门槛完成后，再决定是否进入第二阶段。
