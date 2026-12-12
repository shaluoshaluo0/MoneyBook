# 开发进度

## 第二阶段 test.6（开发中）

- #26 两项任务在 Kotlin 编译时失败。已修正等号对字符串重复调用 toPlainString 的问题，待新提交验证。

- 金额主体和计算器图标均打开自定义 BigDecimal 计算器；日期主体及图标均打开 Material 3 日期选择器。
- 已增加真实 Compose UI 仪器测试，覆盖金额主体/图标、计算器精确回填与取消、日期主体/图标、确认及账单保存。versionCode 6，Room 结构不变。
- 等待 GitHub Actions 完整测试及固定签名审批、test.5→test.6 覆盖安装验收；真机验收前不进入第三阶段。


## 第二阶段 test.5（2026-12-13）

- [Actions #22 第 2 次运行](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49003491574) 对应提交 `716e11190df480e15d4701345b19de51c0684c24`，build、instrumentation、delivery 全部成功；debug-signing 已本人审批。
- JVM、Lint 构建检查通过；API 35 KVM 仪器测试 7/7 通过，含 Room 迁移及重开后历史和余额保持。Lint 报告已生成并上传。
- 固定签名与证书校验通过：应用包名 `com.personal.moneybook`，versionCode 5（`0.1.0-test.5`），证书 SHA-256 `e9fb75db47ec704c92fe8d7a5d74413f3c443cbe3038e0b0ab86c5f8ae0b16d2`，与 test.4 固定签名一致。API 35 KVM 从 versionCode 4 原地升级到 5，升级前后断言通过，报告包含数据保留测试 `UpgradePersistenceTest.dataSurvivesReplacement`。
- [下载 test.5 固定签名 APK 及 SHA256SUMS](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49003491574/artifacts/16630296074)，Artifact ZIP SHA-256 `c0bf3ef58587c9549f7fdbda4c3f8946d793b1e0c0faa947174f5876f2088d4c`。APK 自身 SHA-256 列在 ZIP 内 `SHA256SUMS`。
- 当前阶段等待用户真机验收。验收通过前不进入第三阶段。

## 第二阶段待真机验收

本地账本、账户、分类、收入、支出、转账、账单编辑删除与余额计算已实现。真机按[测试计划](TEST_PLAN.md)验收。

## 既往交付

test.4、test.3 及公开前整改记录保留在后续章节。

## 第二阶段 test.4（2026-12-13）

- [Actions 运行](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48996965201) 对应提交 `90080b5645ebe71fd54f5e98574827891e1f6979`，build、instrumentation、delivery 全部成功。用户本人审批签名环境。
- JVM 2/2，API 35 KVM 仪器测试 5/5，含 Room v1→v2 迁移；Lint 0 错误、36 条警告。固定证书检查和 KVM 3→4 覆盖安装及账务保留均通过。
- APK SHA-256 `5d028f00b27a46533ade920c170fd6e7ac7dbfa08647c60038749e0cdb95e91e`，证书 SHA-256 `e9fb75db47ec704c92fe8d7a5d74413f3c443cbe3038e0b0ab86c5f8ae0b16d2`。
- 第二阶段仍待真机验收。通过后再开始第三阶段。

## 第二阶段待真机验收（2026-12-12）

本地账本、账户、分类、收入、支出、转账、账单编辑删除与余额计算已实现。第一阶段真机仅验收了导航。第二阶段按[测试计划](TEST_PLAN.md)验收通过后再开始第三阶段。

## 公开前整改

- 私有仓库的 [Android CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48991076964) 对应 `3c9c606`。普通 CI 构建成功，JVM 2/2、API 35 KVM 仪器测试 5/5（含 Room 迁移），Lint 0 错误、36 条警告。交付任务跳过，仅上传三份报告。
- 已清理本机旧构建目录、GitHub 上 3 份旧 APK、2 份中间输入及 37 个缓存，保留当前验收包、报告与 Git 历史。未新增项目许可证。
- Git 历史及此前 13 次运行日志的常见凭据检查未见异常。本机公开证书指纹吻合，签名材料只由用户本机管理。公开前整改详情见[交接](HANDOFF.md)。

## 固定签名第二阶段测试版（2026-12-12）

**交付 0.1.0-test.3**　[Artifact](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48986086914/artifacts/16621228768)，本机文件 `deliveries/MoneyBook-0.1.0-test.3.apk` 已由 Git 忽略。

- APK SHA-256 `35b9952c06c0d70c41526da45933627bdf14da932c0a7e329e3e093505ffc404`；证书 SHA-256 `e9fb75db47ec704c92fe8d7a5d74413f3c443cbe3038e0b0ab86c5f8ae0b16d2`。
- 固定签名 KVM 2→3 覆盖安装及账务持久化通过；原始第一阶段安装证书不同，不能直接升级。细节见[签名交接](DEBUG_SIGNING.md)。
