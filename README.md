# 随心记账（MoneyBook）

本地优先、免费、无广告、无需登录的 Android 记账应用。账单不上传网络，应用不声明 INTERNET 权限。“随心记账”及 `com.personal.moneybook` 当前仅为开发占位身份，正式发布和最终 APK 构建前必须确认应用名称、图标、包名、主题颜色及正式版本号。

## 当前阶段

当前仅完成第一阶段项目骨架：Compose 五项底部导航、Room 基础实体及 DAO、构建脚本、基础单元测试和 GitHub Actions 工作流。记账、统计、导入导出等尚未实现。

## 构建环境

- JDK 17、Android SDK 35（含 Build Tools）
- Gradle 8.9、AGP 8.7.3、Kotlin 2.0.21
- 最低 Android API 26

本机环境检查未发现 Java/Gradle/ADB/Android SDK；请安装 Android Studio 并由其安装 JDK 17 和 Android SDK 35 后构建。GitHub Actions 提供在线编译路径。Gradle Wrapper 8.9 文件已纳入项目。

## 构建

工作流在推送和手动触发时执行 JVM 单元测试、Android Lint、Debug APK 构建，并上传 APK 与测试/Lint 报告。

### 首次上传到 GitHub 私有仓库

仓库地址和本地 `origin` 已配置，分支为 `main`。首次提交前先检查 `git status` 和 `.gitignore`；确认安全后提交并推送 `main`。推送后在 GitHub 仓库 **Actions** 查看 Android CI。成功后进入运行记录 **Artifacts** 下载 APK、测试报告和 Lint 报告；失败时检查日志、修复后再推送。

不要提交签名密钥、密码或 `local.properties`。上传前再次检查 `git status` 和 `.gitignore`。

## 文档

开发要求见 [AGENTS.md](AGENTS.md) 和 `docs/`。功能状态以 `docs/PROGRESS.md` 为准。
