# 随心记账（MoneyBook）

本地优先、免费、无广告、无需登录的 Android 记账应用。账单不上传网络，应用不声明 INTERNET 权限。“随心记账”及 `com.personal.moneybook` 当前仅为开发占位身份，正式发布和最终 APK 构建前必须确认应用名称、图标、包名、主题颜色及正式版本号。

## 当前阶段

第二阶段已实现默认本地账本、账户与收支分类维护、收入／支出／转账、明细编辑删除和余额计算。当前使用一个默认账本，统计页仍为占位，尚未实现导入导出和备份恢复。验证状态见 [开发进度](docs/PROGRESS.md)，设备验收见 [测试计划](docs/TEST_PLAN.md)。

## 构建环境

- JDK 17、Android SDK 35（含 Build Tools）
- Gradle 8.9、AGP 8.7.3、Kotlin 2.0.21
- 最低 Android API 26

本机环境检查未发现 Java/Gradle/ADB/Android SDK；请安装 Android Studio 并由其安装 JDK 17 和 Android SDK 35 后构建。GitHub Actions 提供在线编译路径。Gradle Wrapper 8.9 文件已纳入项目。

## 构建

推送到 main/master、提交拉取请求或手动触发 Android CI 后，基础任务执行 JVM 单元测试、Android Lint 和 Debug APK 构建，独立仪器任务在 API 35 模拟器上运行 Room 测试。两项都成功才算 CI 通过。仅修改 docs/、README.md 或 AGENTS.md 的推送和拉取请求不触发构建。

### 获取测试版

使用有仓库读取权限的 GitHub 账号登录，进入 [Android CI](https://github.com/shaluoshaluo0/MoneyBook/actions/workflows/android.yml)，按提交号核对运行记录，从 **Artifacts** 下载 `moneybook-debug-apk` 并解压得到 `app-debug.apk`。基础任务单独成功时也会上传 APK，验收前请核对仪器任务结果。不同运行的调试签名可能不同，若覆盖安装提示签名冲突，请保留原应用和数据，换用独立测试设备。

不要提交签名密钥、密码或 `local.properties`。上传前再次检查 `git status` 和 `.gitignore`。

## 文档

开发要求见 [AGENTS.md](AGENTS.md) 和 `docs/`。功能状态以 `docs/PROGRESS.md` 为准。
