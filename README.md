# 随心记账（MoneyBook）

[第五阶段开发记录、限制及验收清单](docs/TEST12.md)。验证分支 b787cc5 的 JVM 19 项通过，Lint 0 错误、39 警告。新增独立模拟器跨安装恢复检查，待签名流程验证。

## 2026-12-13 第五阶段启动

第三阶段已验收，第四阶段并入第三阶段，高级统计暂缓。转账已取消。以 test.11、Room v4 为基线，开发 CSV、批次管理、未加密完整备份恢复、定期备份与清空。第六阶段暂不开发。以下旧计划及验收状态以本节为准。

本地优先、免费、无广告、无需登录的 Android 记账应用。账单不上传网络，应用不声明 INTERNET 权限。“随心记账”及 `com.personal.moneybook` 当前仅为开发占位身份，正式发布和最终 APK 构建前必须确认应用名称、图标、包名、主题颜色及正式版本号。

## 当前阶段

当前测试版为 test.11。支持本地账本、账户、收入与支出、分类、账单编辑删除、余额和月度／年度／自定义统计。导入导出和备份恢复尚未实现。参见[整改报告、下载及真机验收](docs/TEST11.md)。

## 构建环境

- JDK 17、Android SDK 35（含 Build Tools）
- Gradle 8.9、AGP 8.7.3、Kotlin 2.0.21
- 最低 Android API 26

构建与完整自动化验证使用 GitHub Actions。本机验签使用临时 Java 17 运行时与 Build Tools 35.0.0。Gradle Wrapper 8.9 文件已纳入项目。

## 构建

推送仓库分支或手动触发 Android CI 后，基础任务执行 JVM 单元测试、Android Lint 和 Debug APK 构建，独立仪器任务在 API 35 模拟器上运行 Room 和 Compose 测试。两项都成功才算 CI 通过。仅修改 docs/、README.md 或 AGENTS.md 的推送不触发构建。公开签名记录单独触发覆盖验收。

### 获取测试版

测试版仅由本机固定开发证书签名。普通 Android CI 提供测试报告及 `moneybook-unsigned-inputs` 构建输入，不能直接安装。通过“固定签名覆盖安装”工作流后，从其 Artifacts 下载 `moneybook-fixed-debug-<源运行ID>` 并解压。交付状态见 [开发进度](docs/PROGRESS.md)，操作见 [签名规范](docs/DEBUG_SIGNING.md)。原第 4、9 次测试版与固定签名不兼容，请保留原安装和数据。正式签名另行管理。

不要提交签名密钥、密码或 `local.properties`。上传前再次检查 `git status` 和 `.gitignore`。

## 文档

开发要求见 [AGENTS.md](AGENTS.md) 和 `docs/`。功能状态以 `docs/PROGRESS.md` 为准。
