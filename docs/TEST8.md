# 第二阶段 UI 与分类验收记录

## 最终交付 test.8（2026-12-13）

仅交付 [固定签名 APK 压缩包](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49033380868/artifacts/16642140883)。解压后为 app-debug.apk 和 SHA256SUMS。本地已核对的同一文件位于 `deliveries/MoneyBook-0.1.0-test.8.apk`。test.7 已被替代。勿安装普通构建输入。真机验收仍待用户完成。

| 核验项 | 结果 |
| --- | --- |
| 应用 | 随心记账，com.personal.moneybook，0.1.0-test.8，版本码 8，API 26 起 |
| [Android CI #38](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49032831992) | 源提交 `3400a6e160cdb6f3e7a1d40a135373bb05bbbbca`，build 与 instrumentation 成功 |
| Kotlin、Gradle、JVM | 编译成功，JVM 11 项全部通过，失败 0 |
| API 35 KVM | 26 项通过，失败 0，跳过 0。Room 10/10（仓库 6、迁移与重开 3、持久化 1），Compose 及界面资源检查 16/16（Activity 11、第二阶段专项 5，含 1 项离线资源加载） |
| Lint | 0 错误、39 警告。比基准多一条 AppBundleLocaleChanges，涉及按语言分发的 App Bundle。当前是完整测试 APK。未抑制警告 |
| [固定签名覆盖安装 #4](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49033380868) | 公开签名记录提交 `ae197023c556f2660198de8f3add9cd09f39f158`，版本 6、7、8 各通过一项。无卸载或清除数据 |
| 本机签名输入 ZIP SHA-256 | `7bee6913e5313b9b86299c8fd5b910167fa21dd94baf00dc4c1353b33c66de7f` |
| 交付 ZIP SHA-256 | `f720bdb02fbbb5497441d3f7230ec279f227a7fac51c2b6a4dda0f1fd9b9f989` |
| APK SHA-256 | `e5a9fd85c7b647266b7083e8d4aa0a5747b0268fbe442117e9b71571ee1da084` |
| 单签名证书 SHA-256 | `e9fb75db47ec704c92fe8d7a5d74413f3c443cbe3038e0b0ab86c5f8ae0b16d2`，v2 和 v3 验签通过，与 test.6、test.7 相同 |

用本机固定证书签名，向仓库仅提交签名公开块及运行元数据和摘要。官方交付 APK 与本机签名件逐字节相同。权限清单无 INTERNET 或宽泛存储权限。本次为开发测试版，未进行正式发布。

## 实现与验证范围

- 新增 EntriesPage.kt 和 data/EntryPeriod.kt。明细按设备当前自然月启动，按本地日序左闭右开筛选，可选全部。使用 DAO 已排序的明细按日分组，收入、支出、结余按币种独立以整数汇总，排除转账。实际余额沿用完整流水查询，可折叠。明细筛选沿用全量 Flow 后内存筛选，尚未对超大历史库做性能压测。
- MainActivity.kt 与新增 TransactionForm.kt 负责状态恢复、三段式表单、时间输入、单次自动打开内置计算器和防重。最近账户取同类型现存账单中编号最大的有效账户，编辑优先保留旧账户。极小窗口或大字体时顶部可跟随列表滚动，极矮窗口内底部也可滚动。四列一级与行下二级共用惰性列表。转账独立双账户。
- CategoryEditor.kt、Glyphs.kt、100 个 VectorDrawable 与 MIT 原文支持两级自定义。完整名称、5 项替换和 12 种颜色见[图标清单](ICONS.md)。保留分类原名、排序、主键、引用和停用状态。自定义使用既有 icon 和 colorArgb。
- 修改 Entities、Daos、LedgerRepository、MoneyBookDatabase 和 MoneyBookViewModel。Room v2→v3 只新增可空 INTEGER secondOfDay，v1→v2 路径保留。旧记录显示“未记录时间”。[结构文件](../app/schemas/com.personal.moneybook.data.MoneyBookDatabase/3.json) 与 #38 实际导出内容一致。
- EntryPeriodTest、StageTwoUiTest、TransactionFormUiTest、LedgerRepositoryTest、MigrationTest、UpgradePersistenceTest 覆盖月界、跨年、闰年、余额、精度、时间修改和取消、重建与重开、真实日期组件、双击防重、大小布局、图标和历史关联等。新增保存用例在同帧调用两次并回放旧回调，独立 Room 回读只新增一条。
- 已在隔离模拟器安装 test.6 原包，写入两账户、含子分类的 12 项分类和收支转账三条，使用实际已签 APK 连续覆盖到 test.7、test.8。逐次核对余额 120.00 和 20.00、备注、日期、关联及空时间，并验证中间修改的图标颜色留存。另独立验证 v1→v3、v2→v3 和重开。未单独实测跳过版本 7 的 6→8 APK 直接覆盖。手机请仅安装 test.8。
- [13 张模拟器截图](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49032831992/artifacts/16641363134) 及本地离线图集 `deliveries/test.8-界面截图.html`。entries、form、date 来自实际 Activity 及日期弹窗，01 至 10 来自运行真实组件的 Compose 测试窗口。测试日期固定在 1970 年 1 月或取模拟器运行日。均为虚构数据。截图不代表 S24+ 实机显示。
- 三星键盘、不同系统导航、深色可读性、超长文本与真机升级仍待人工验收。第三阶段统计未开发。

## 包体对比

同为固定证书的 Debug 通用包，均有 arm64-v8a、armeabi-v7a、x86、x86_64。test.6 为 16,655,888 字节，test.8 为 16,831,583 字节，增加 175,695 字节（1.055%）。没有新增依赖或调整代码压缩策略。

按 APK 内 ZIP 条目压缩后计，DEX 增加 100,658 字节，100 个图标增加 50,042 字节（未压缩 135,416 字节），许可文件增加 646 字节，资源表增加 11,076 字节，ZIP 头、对齐及签名等开销净增 13,242 字节，其余增加 31 字节。原生库和其他 res 文件体积不变。图标条目低于 100 KB 目标，资源表和 DEX 的共享开销无法全归因于图标。

## 修改前基准（2026-12-13）

本地主分支干净，远端与本地同为 a56876c15c36c2f1b06b48766f0667137bb3ee0d。相对 [#32](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49019273823) 的 272fda0 仅文档有变动。#32 成功，基准记录 JVM 6/6、API 35 仪器 16/16、Lint 0 错误 38 警告。已用 Build Tools 35.0.0 复验本机 test.6 原包，com.personal.moneybook，版本码 6，0.1.0-test.6，16,655,888 字节，SHA-256 为 e9879489dba1ac26b6e89a79e94d9e6feda3ca31bedfe7b140127f99927b0ab3，单签名 v2/v3 与本机公开证书 e9fb75db47ec704c92fe8d7a5d74413f3c443cbe3038e0b0ab86c5f8ae0b16d2 一致。Room v2 已有 icon、colorArgb，账单仅有本地日序数。

## Samsung Galaxy S24+ 真机验收（待用户执行）

只使用验签交付件。使用虚构账务，勿在反馈里附真实账单。出现签名冲突请停下并保留旧应用及数据。

- [ ] 记录原版本、账户余额和若干跨月记录。选择“更新”，断网启动，检查旧账本、收入、支出、转账、备注、父子分类及日期。旧账单应无虚构时间。
- [ ] 核对本月、相邻月、跨年、空月、全部及按日汇总。转账单独显示，外币独立汇总，展开余额不随月份改变。
- [ ] 点加号，验证自动打开一次、50、10÷2、除零、取消、重开。分别点金额和账户，修改日期及时分秒，切换类型并返回。
- [ ] 检查一级四列、展开收起、子项路径、长列表滚动、编辑旧一级账单。修改两级图标和颜色，取消、恢复默认、重启后核对明细。
- [ ] 用三星键盘输入备注，分别试手势和三键导航、大字体、浅色和深色。检查保存及取消可达，快速双击仅新增一条。编辑和确认删除后核对余额。
- [ ] 试两账户同币转账、同账户及跨币种拦截，重启复核。确认无误后反馈验收结果，第三阶段继续暂停。

## 排查过程

- [#33](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49029011092) 的两个任务均在编译 TransactionForm 时失败。将 maxHeight 判断移至 BoxWithConstraints 的直接作用域。后续缺报告来自编译提前中止。
- [#34](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49029774747) 已编译，JVM 11/11，仪器 22/25。两个余额文本相同导致定位歧义，改为按账户编号核对。两次日期保存测试在坐标双击后没有等到明细。将单击保存与同帧重复提交拆开，独立检查写入数量，未增加等待时间。ATD 全屏截图全黑，改用当前窗口绘制。
- [#35](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49030435476) 仪器 25/26。已保存且回读正确，立即点编辑后无法找到日期字段。将明细提示移到标题栏，切换筛选时关闭提示，增加提示条与悬浮按钮遮挡检查。
- [#36](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49031212141) 编译通过，JVM 11/11，仪器 26/26。验收工作流首次启动因旧下载 Action 不在允许清单内被拒绝。改用现有 gh api 读取同一运行输入并核对 ZIP 摘要，未改仓库安全设置。[覆盖 #3](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49032206836) 验证 6→7。test.7 为过渡构建，不交付。
- [#37](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49032206764) 额外回归中仪器 25/26，快速保存出现两条新增记录。test.8 以单张表单的原子标记保护提交，仅失败时允许重试。除同帧两次调用，还在返回列表后回放旧回调。英文系统的日期组件曾显示英文，现为 Activity 指定简体中文资源，保留本地时区。
