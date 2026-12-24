# 随心记账 · 仅保留收支的整改报告

2026-12-13 · 0.1.0-test.11 · 版本码 11 · com.personal.moneybook · API 26 起

[下载固定签名包](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49075303636/artifacts/16660430207) · [模拟器原图](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49074450655/artifacts/16659274345)

本机安装包为 deliveries/MoneyBook-0.1.0-test.11.apk。23 张窗口原图索引为 deliveries/test.11-模拟器验收.html。历史构建产物有保留期限，访问时可能需要登录。

## 安装前须知

本次以全新安装为主。不会自动清库，也未操作用户手机。若覆盖旧版，旧转账不再显示或影响余额，原来有此类记录的账户余额会改变。旧库中无法作为有效收支映射的行保留在本机封存表，应用不提供查看或恢复入口。手动清除应用数据会删除全部本地记录，包括封存数据。

## 改动与口径

- R1 基线为 main 的 4399b1d，test.10。旧版没有独立转账表或专用明细筛选路由。收支与转账共用账单表，目标账户仅服务于旧类型。
- [R2 数据与调用方](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49073025065) 删除类型常量、目标账户、名称投影、关联查询、校验、收付款状态、专用删除提示和统计排除分支。为保持可编译，同步修改依赖这些字段的表单、明细和测试。两项任务通过。
- Room 3→4 在事务内重建 transactions，移除 toAccountId，categoryId 改为非空，保留主键、四个索引和有效收支字段。仅旧库确有无法映射的行时生成 legacy_v3，按原编号与原始字段 JSON 封存。全新安装仍为四张业务表。未启用破坏迁移。保留 v3 快照，v4 快照与最终 CI 产物逐字节一致。
- 金额仍按最小单位 Long 保存。每账户只关联同账本、同账户、同币种收支。余额为期初加累计收入减累计支出。统计结余为筛选收入减支出。年月、日期范围、未细分、分期、占比、均值及零值规则不变。
- [R3 界面](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49073669190) 验证新增默认支出、两项等宽、自动计算器、保存收入、编辑和空账本。模拟器 43 项通过。保留原计算器和收支明细布局。
- R4 检查运行源码及 v4 快照中已无旧类型、目标账户和方向逻辑。原有 100 个离线矢量、12 色及主题保留，通用双箭头只改标签。统计主页面和图表组件相对基线无差异。保留历史快照和老版本测试所需字段。应用内无旧业务入口。
- 未新增运行时依赖。Manifest 和依赖配置无变化。aapt2 对比仅有同一包内动态接收器保护权限，未新增联网、存储或其他权限。

## R4 与 R5 最终验证

[Android CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49074450655) 源码 de71e5093a536b4e99eab1d83abcf6ad96c96a4c，build 和 instrumentation 同一提交均成功。

| 证据 | 结果 |
|---|---|
| [JVM](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49074450655/artifacts/16659751957) | 15/15，基础 6、日期和币种 5、统计 4 |
| [API 35 KVM](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49074450655/artifacts/16659179517) | 44/44，管理 6、第二阶段界面 8、账单表单 11、账务 9、迁移 5、升级 1、图表 1、统计界面 3 |
| [Lint](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49074450655/artifacts/16659528528) | 0 错误，39 警告，1 信息，警告数与 test.10 相同 |
| [固定签名覆盖安装](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49075303636) | 原包 6→7→8→9→10→11 各步通过，独立空模拟器安装 11、空库初始化及启动通过 |

第三阶段测试涵盖月度、年度、自定义、边界和闰年、账户币种、父子及未细分、均值、图表点击、分期账单、返回和空数据。账务测试另核对每次变动后的统计及余额。无跳过，保留快速保存、计算器、分类、账户、日期时间等回归测试。

核对 CI 压缩包与五个输入摘要后由 scripts/Sign-TestApks.ps1 本机签名。scripts/test_signature.py 导出并验证公开签名块，记录提交 4df3721。下载包与本机已签文件逐字节一致，v2、v3 验签通过，仅一位签名者。

- APK SHA-256 为 `279bae1995689dcae71506b8774021ade58e394df70a6a451e694146184e5bef`
- 证书 SHA-256 为 `e9fb75db47ec704c92fe8d7a5d74413f3c443cbe3038e0b0ab86c5f8ae0b16d2`

| 版本 | 字节 | KiB |
|---|---:|---:|
| test.10 | 16,962,655 | 16,565.09 |
| test.11 | 16,946,271 | 16,549.09 |
| 减少 | 16,384 | 16.00 |

## 测试调整原因

没有删除测试文件。下列调整覆盖所有变更过的测试套件。

- LedgerRepositoryTest 中原收支转账混合用例改为收支增删改，重算预期余额。历史分类与跨币种转账拒绝改为历史分类和非法类型拒绝。仅针对无效转账及合并余额的用例替换为 editsRecalculateBothAccountsAndStatistics，验证账户变更、类型变更、期初修改、删除、外币隔离和大额精度。双向引用删除保护改测两种收支的零余额保护。
- StageTwoUiTest 将方向行换为第二账户支出，验证单账户名称；切换第三类型改为切回支出并验证分类、账户。截图帮助方法支持同时期的不同原始窗口。
- ManagementUiTest 新增 twoEqualKindsAndAccountTotals，确认只有两项、默认支出、自动弹窗、收入保存、编辑改账户和类型及双账户余额。
- EntryPeriodTest 和 StatisticsTest 调整账单构造参数，移除已废弃类型的样本，保留分币种与统计断言。StatisticsUiTest 同步样本并新增 newlyInitializedLedger 空库截图与断言。
- MigrationTest 旧版重开目标改为 v4，新增 v3 时间、封存及目标列移除验证。TransactionFormUiTest 注册新迁移。UpgradePersistenceTest 按旧版和新版各自模型核对，旧 APK 仍须验证原三笔，新版核对两笔收支及封存记录。历史字段仅用于旧库验证。
- CI 提高管理、迁移和统计界面最低执行数。签名验收新增 test.10 原包和摘要，保留更早版本升级链。

## 模拟器截图

B00 和 B02 分别为同一次点击加号时的底层表单和计算器窗口原图，未作合成。B01、B03、B04 为支出、收入、编辑，B05、B06 为明细和余额。S01–03 为三种统计主页，B10–11 为新建 Room 空账本。S04–14 为统计下钻、提示和空数据等。测试样本未写入交付包。统计组件测试指定深色主题，管理测试使用模拟器默认主题。

## Galaxy S24+ 真机清单（待验收）

- [ ] 仅使用本页 test.11 固定签名包。确认无重要记录后再自行决定是否清除旧数据，核对新装空账户、空账单及统计零值。
- [ ] 建立现金 100.00、银行卡 0.00 两个人民币账户，另建美元账户。点加号验证计算器自动出现，关闭后仅支出、收入两项等宽，默认支出。
- [ ] 现金收入 50.00、支出 10.00，现金余额 140.00，统计结余 40.00。将支出改到银行卡，两账户分别 150.00 和 −10.00，结余仍为 40.00。
- [ ] 把银行卡支出改为收入并选收入分类，余额 10.00，结余 60.00。删除该笔后银行卡回到 0.00。修改现金期初为 200.00，现金余额 250.00，统计结余 50.00。
- [ ] 核对外币独立、日期时间、备注、分类、编辑、取消删除、快速连续保存和重启。检查新增、编辑、明细、账户和图标列表中没有旧入口。
- [ ] 验证三种统计模式、筛选、柱图和环图、排行、未细分、分期账单、返回和增删改刷新，检查大字号、深色及窄屏。

尚未实测 S24+。窄屏模拟器保留原明细浮钮和长分类换行，需在真机检查遮挡。既有 Lint 警告未在本次整改。计算器尺寸、分类与账户管理、明细和统计布局等其他整改暂缓。等待用户反馈，不进入第四阶段。随心记账仍为暂定名称，正式构建前须另行确认名称、图标、包名、主题颜色及版本号。

## 文件清单

没有整文件删除。删除的功能位于共用文件内部。以下路径相对仓库根目录。

- 新增 `app/schemas/com.personal.moneybook.data.MoneyBookDatabase/4.json`
- 新增 `docs/TEST11.md`
- 修改 `.github/check-tests.py`
- 修改 `.github/test-signatures.json`
- 修改 `.github/verify-upgrade.sh`
- 修改 `.github/workflows/verify-upgrade.yml`
- 修改 `README.md`
- 修改 `app/src/androidTest/java/com/personal/moneybook/ManagementUiTest.kt`
- 修改 `app/src/androidTest/java/com/personal/moneybook/StageTwoUiTest.kt`
- 修改 `app/src/androidTest/java/com/personal/moneybook/StatisticsUiTest.kt`
- 修改 `app/src/androidTest/java/com/personal/moneybook/TransactionFormUiTest.kt`
- 修改 `app/src/androidTest/java/com/personal/moneybook/data/LedgerRepositoryTest.kt`
- 修改 `app/src/androidTest/java/com/personal/moneybook/data/MigrationTest.kt`
- 修改 `app/src/androidTest/java/com/personal/moneybook/data/UpgradePersistenceTest.kt`
- 修改 `app/src/main/java/com/personal/moneybook/DeletionDialogs.kt`
- 修改 `app/src/main/java/com/personal/moneybook/EntriesPage.kt`
- 修改 `app/src/main/java/com/personal/moneybook/Glyphs.kt`
- 修改 `app/src/main/java/com/personal/moneybook/MoneyBookViewModel.kt`
- 修改 `app/src/main/java/com/personal/moneybook/TransactionForm.kt`
- 修改 `app/src/main/java/com/personal/moneybook/data/Daos.kt`
- 修改 `app/src/main/java/com/personal/moneybook/data/Entities.kt`
- 修改 `app/src/main/java/com/personal/moneybook/data/LedgerRepository.kt`
- 修改 `app/src/main/java/com/personal/moneybook/data/MoneyBookDatabase.kt`
- 修改 `app/src/main/java/com/personal/moneybook/data/Statistics.kt`
- 修改 `app/src/test/java/com/personal/moneybook/EntryPeriodTest.kt`
- 修改 `app/src/test/java/com/personal/moneybook/StatisticsTest.kt`
- 修改 `docs/CHANGELOG.md`
- 修改 `docs/CSV_FORMAT.md`
- 修改 `docs/DATABASE.md`
- 修改 `docs/HANDOFF.md`
- 修改 `docs/PROGRESS.md`
- 修改 `docs/REQUIREMENTS.md`
- 修改 `docs/STATISTICS.md`
- 修改 `docs/TEST_PLAN.md`
- 修改 `docs/UI_DESIGN.md`
- 修改 `gradle.properties`
