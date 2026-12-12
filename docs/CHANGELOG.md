# 更新记录

## 未发布 0.1.0（阶段一）

- 初始化 Android Compose 项目骨架及五项导航。
- 建立 Room 初始实体结构、Gradle 依赖目录和基础金额测试。
- 创建中文开发文档和 GitHub Actions Debug APK 构建工作流。
- 当前未进行构建验证，未生成 APK。
- 用户报告阶段一基础框架真机验收通过：启动、中文、五页切换和导航状态正常；数据库读写与实际记账功能未在该次验收中验证。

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
- 已创建本地根提交 `ee7dd15e4c89d7bb9be7c79fd9569f16be078fdf`（初始化 MoneyBook 第一阶段工程），进度记录更新已通过普通非强制推送发布。
- 初次 GitHub HTTPS 查询/推送遇到连接重置/超时，随后普通非强制推送成功；最近一次状态检查确认本地 `main` 与 `origin/main` 同步。
- 本机构建因缺少 Java/JDK 失败；Actions 第 3 次运行失败且未生成 APK Artifact。
- GitHub Actions 第 3 次运行的 Wrapper 校验通过，但 Android SDK 初始化因默认请求已移除的 `tools` 包失败，后续构建步骤跳过。工作流已改为跳过 action 默认包安装并单独安装 API 35 平台与 Build Tools；待新一轮 CI 验证。
- 设置 `android-actions/setup-android@v3` 的 `packages: ''` 后，GitHub Actions 第 4 次运行成功；Wrapper 校验、SDK 初始化、JVM 单元测试、Android Lint 和 Debug APK 构建均通过。APK、测试报告和 Lint 报告 Artifact 已上传。
- Debug APK Artifact ID 为 `16615955261`，大小约 9.2 MB，有效期至 2027-03-12；尚未设备安装验收。
- 第二阶段 CI 模拟器已通过 TCG 软件模拟启动 `google_atd`；第 7 次运行在启动测试前因 `gradlew` 执行权限失败（退出码 126），已改为通过 `bash` 调用 Wrapper，实际仪器测试待重跑验证。
