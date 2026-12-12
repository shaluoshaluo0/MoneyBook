# 更新记录

## 未发布 0.1.0（阶段一）

- 初始化 Android Compose 项目骨架及五项导航。
- 建立 Room 初始实体结构、Gradle 依赖目录和基础金额测试。
- 创建中文开发文档和 GitHub Actions Debug APK 构建工作流。
- 当前未进行构建验证，未生成 APK。

## 第一阶段补充

- 新增 Room 基础 DAO、schema 输出设置及官方 Gradle 8.9 Wrapper JAR/脚本。
- GitHub Actions 增加 JVM 测试、Lint、APK 构建和报告 Artifact。
- 扩展 Git 忽略规则，排除本地数据库、备份和构建 APK/AAB。
- 增加正式发布前应用名称、图标、包名、主题色、版本号确认要求。
- 版本兼容性查阅 Android/Gradle 官方文档；本机仍未构建，结果待 CI 验证。

## 仓库准备（未提交）

- 更新 README，反映已配置的 `origin` 和 `main`，删除过时的首次建仓操作说明。
- 复核 Gradle 8.9 Wrapper JAR 与分发 ZIP 的 SHA-256，均与 Gradle 官方发布校验值一致。
- 提交前安全检查未发现凭据、签名文件、个人账单、数据库或本地配置；扫描命中仅为忽略规则、文档说明和校验设置。
- GitHub Actions 配置检查包含 JDK 17、Android SDK 35、Wrapper 校验、JVM 测试、Lint、Debug APK 构建与报告上传；尚未触发或验证运行。
- 已创建本地根提交 `ee7dd15e4c89d7bb9be7c79fd9569f16be078fdf`（初始化 MoneyBook 第一阶段工程），并创建进度记录提交 `908e1cb3ab3b51e8046ea7debb215c0c2151e3ee`。
- 初次 GitHub HTTPS 查询/推送遇到连接重置/超时，随后普通非强制推送成功；远程 `main` 已核实指向最新提交。
- 本机构建因缺少 Java/JDK 失败；当前没有 Actions 运行状态或 APK Artifact 的可查询连接，故 CI 与 APK 尚未验证。
