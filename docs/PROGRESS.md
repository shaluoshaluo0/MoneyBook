# 开发进度

## 固定签名第二阶段测试版（2026-12-12）

**当前交付**　[下载 0.1.0-test.3](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48986086914/artifacts/16621228768)，Artifact `moneybook-fixed-debug-48984942468`，有效期至北京时间 2027-03-12 22:33。本机文件 `deliveries/MoneyBook-0.1.0-test.3.apk` 已由 Git 忽略。已下载校验 ZIP，解压文件与本机签名文件逐字节相同，共 16,606,637 字节。

- APK SHA-256 为 `35b9952c06c0d70c41526da45933627bdf14da932c0a7e329e3e093505ffc404`。
- 证书 SHA-256 为 `e9fb75db47ec704c92fe8d7a5d74413f3c443cbe3038e0b0ab86c5f8ae0b16d2`。前一版本、当前版本和仪器包均已用 apksigner 验证。最低 API 26，未新增网络或宽泛存储权限。
- [固定签名覆盖安装](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48986086914) 成功。提交 `b73887a` 只用公开签名块与第 11 次 CI 输入还原三份本机签名文件，在 API 35 KVM 空白模拟器执行安装、升级前校验、`adb install -r` 和升级后校验。versionCode 从 2 增至 3。数据库仍在，收入、支出、转账共 3 笔，账户名、分类引用、备注与现金 120.00、银行卡 20.00 的余额均通过断言。未使用手机或已有模拟器实例。

### 构建及交付范围

- 增加签名校验工具后的 [第 12 次回归](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48986086964) 中，基础构建、Lint、JVM 2/2、KVM 仪器 5/5 均通过。交付包使用第 11 次已核对的输入，未替换为第 12 次构建的中间产物。

- 用户确认当前 GitHub 个人私有库没有环境必需审核人，选择完整 CI 加本机签名。未上传密钥，未配置 Secrets，未改变仓库可见性。原测试密钥与本机加密副本均已验签，用户选择稍后接入独立离线备份介质。
- 第 10 次运行构建和仪器任务均通过，云端签名未启用。随后移除云端签名任务。[第 11 次 Android CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48984942468) 对应提交 `8d75869f3220304f05d835704feee6aac9a20356`，JVM 2/2、API 35 KVM 仪器 5/5（含 Room 迁移）、Debug 构建及报告上传成功。Lint XML 实查 0 错误、36 条警告，未降低验收要求。
- 第 11 次输入 Artifact `16621446667` 已验摘要，两个开发版本由同一提交构建。仅在本机签名，包名保持 `com.personal.moneybook`，当前 versionCode 3、versionName `0.1.0-test.3`。测试证书和操作步骤见 [固定签名规范](DEBUG_SIGNING.md)。
- 已核实原始第 4、9 次 APK 不能覆盖升级到固定签名。用户手机原应用和数据未动，尚待独立设备真机验收。未进入第三阶段或正式构建。

## 原始 APK 覆盖安装阻塞（历史）

用户报告第一阶段覆盖安装第二阶段失败，手机原应用及数据仍保留。对第 4、9 次原始 APK 实测确认同包名、同版本、不同签名证书，无法直接覆盖。未发现第一阶段原私钥。暂停第三阶段及原包覆盖测试。详见 [签名复核与处理方案](DEBUG_SIGNING.md)。既有 CI 成功仅适用于原构建，未证明升级安装成功。

## 原第二阶段构建结果（2026-12-12）

第二阶段 Debug 测试版和自动化验证已完成，真机验收待执行。构建提交 `664806b7c69b9645d1b68204436e121ebcb4fa4e`，[第 9 次 Android CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48979700733) 整体成功。以下结果取代原交接快照中的待确认状态。

| 检查 | 实际结果 |
| --- | --- |
| 第 8 次运行 `48977135834` | 测试进程崩溃，完成 0 项。后续 JVM、Lint、APK 构建和上传跳过，无 Artifact。未重跑 |
| 第 9 次基础任务 `150649407964` | JVM 金额测试 2/2，Lint 完成，assembleDebug 成功 |
| 第 9 次仪器任务 `150649407696` | KVM 可用，API 35 模拟器运行 Room 账务 3 项、旧库升级重开 1 项，4/4 通过 |
| 报告 | [JVM](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48979700733/artifacts/16618498521)、[Lint](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48979700733/artifacts/16618324161)、[Room](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48979700733/artifacts/16618754085) 均已上传 |

Lint XML 实查 0 错误、36 警告。依赖及 AGP 版本提示 33 条，OldTargetApi、DataExtractionRules、MissingApplicationIcon 各 1 条。未关闭检查或变更应用依赖。发布前需复核目标平台、数据提取规则及正式图标。

### 旧版下载和校验（仅供诊断，不再交付）

登录有仓库读取权限的 GitHub 账号，下载 [moneybook-debug-apk](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48979700733/artifacts/16618683270)，解压得到 `app-debug.apk`。GitHub 标示到期时间为 2027-03-12 21:26（北京时间）。已校验 ZIP 与 GitHub 摘要一致，解压 APK 为 16,606,041 字节，SHA-256 与构建日志一致。

```text
836db93bb18d10a5ffa1cf412868dcdee303c3cb0bd68237a9e1d4a68df2348c
```

本机副本位于 `app/build/verified-ci-9/app-debug.apk`，已确认由 Git 忽略。扫描 APK 清单未发现 INTERNET 或宽泛存储权限。本机没有执行 Android 编译，自动化结果来自 CI。本地用合成 XML 检查报告脚本，JVM、Room 各 7 种情形均符合预期。

### 效率与待办

- 第 8 次运行的设备权限不足，模拟器以 TCG 启动。从启动命令到报告开机约 321 秒，第 9 次启用 KVM 后约 47 秒。两次任务日志跨度分别约 15 分 41 秒（失败）和 8 分 53 秒（并行任务中较长的一项）。本次基础任务约 7 分 19 秒，独立产出 APK。以上为两次实际观察，不能推算长期平均耗时。
- 两任务独立编译，存在重复的 Runner 用时。第 9 次仪器任务收尾遇到部分 Gradle 缓存键写入竞争，未影响测试与报告。后续如持续出现，可评估单任务写共享缓存。保留两项必过要求。
- 按 [真机验收清单](TEST_PLAN.md) 核对覆盖安装、离线记账、余额及重启持久化。现有测试使用模拟器和独立测试库，未验证实际旧 APK 覆盖安装。当前使用单个默认账本，未实现多账本切换。正式发布仍受 [发布检查清单](RELEASE_CHECKLIST.md) 约束。

## 第一阶段

- 基础框架真机验收（用户报告通过）：App 可启动，中文显示正常，明细、统计、记账、账户、我的五页可切换，导航选中状态正常，占位内容符合当时开发阶段。该次验收没有覆盖数据库读写或真实记账。
- Compose/Material 3 工程、Room 初始 schema、Gradle 8.9 Wrapper、中文文档及 GitHub Actions 基础工作流已建立。Manifest 未声明 INTERNET 权限。
- Actions 第 4 次运行（run ID `48970747868`）针对第一阶段提交通过 JVM 测试、Lint、Debug APK 构建并上传 Artifact `moneybook-debug-apk`（Artifact ID `16615955261`）。这是第一阶段产物，不能视为第二阶段 APK。

## 第二阶段实现（原始交接快照）

代码于 `470f654`（实现账单账户与分类基础功能）加入本地账本、账户和收支分类管理，收入/支出/转账录入、账单列表与编辑/删除、表单校验和操作反馈；底部五项导航改用统一 Material 矢量图标，中央记账入口突出，并协调状态栏颜色。没有预置虚假账单或账户。

金额按 `Long` 最小货币单位保存，并使用精确十进制解析/格式化；账单新增、编辑、删除和账户/分类关联写入通过 Room 事务完成。余额由期初余额及收入、支出、转入、转出流水实时计算，不冗余存储。转账表示为一笔流水，不重复记作收入和支出；不允许向同一账户转账或跨币种转账。分类停用或改名保留账单中的历史分类引用。

数据库由 v1 增至 v2，使用显式非破坏性迁移。复核阶段一源码后确认 v1 已有分类启用字段，v2 只增加该字段索引。原交接时实现和迁移尚未通过本地或 CI 测试验证。

已编写金额精度 JVM 测试和 Room 仪器测试，覆盖收入/支出/转账、账单编辑与删除、余额一致性、分类改名保留引用、非法转账回滚等。测试是否通过仍待 CI 第 8 次运行结果确认。

## Git 与 CI 状态（原始交接快照）

- 最近检查（2026-12-12）：`main` 与 `origin/main` 同步，工作区无未提交改动；最近三次提交依次为 `b25e154`、`f63993c`、`470f654`。本次交接文档修改完成后会成为未提交变更。
- 第 6 次 Actions（run ID `48974873334`）失败：Runner 不支持硬件虚拟化，模拟器默认 `-accel off`，而该模拟器不支持此模式；测试没有运行。修复是在 emulator runner 配置 TCG 软件模拟所需的 `ANDROID_I_WANT_MY_TCG: yes`、使用 `google_atd` 并延长启动超时，见 `f63993c`。
- 第 7 次 Actions（run ID `48976192701`）中 TCG 模拟器已启动，但 action 直接调用 `./gradlew` 时因 Windows checkout 文件没有 POSIX 可执行位而 `Permission denied`，退出码 126，测试命令未运行。修复是在工作流中用 `bash ./gradlew connectedDebugAndroidTest` 调用 Wrapper，见 `b25e154`。
- 第 8 次 Actions：run ID `48977135834`，对应提交 `b25e15400651251ef9881a222bcbf7ae246aa333`。最后一次观察到的状态为 `in_progress`，正在运行数据库和账务仪器测试步骤。按用户要求，本次交接不再查询状态，也不取消该运行；后续状态未知。
- 本机缺少 Java/JDK，先前本地 Gradle 命令因找不到 Java 退出码 1。当前尚无第二阶段测试、Lint、构建或 APK 成功结果。本次不得据此声称第二阶段构建已成功。

## 交接时尚未完成

- 获取并审阅第 8 次 Actions 真实终态与测试日志；如失败，定位真实原因修复并由后续授权流程验证。
- 确认仪器测试通过后，再确认 JVM 单元测试、Lint、Debug APK 构建及 Artifact 均实际执行成功。
- 第二阶段 Debug APK 尚未验证/交付；尚未完成第二阶段安装覆盖和数据库读写真机验收。
- 完成账户、分类、增删改、转账、余额、重启持久化和异常输入的真机验收。此前用户报告仅适用于第一阶段基础框架。

## 产品与开发约束

- 简体中文；产品暂名“随心记账”；包名 `com.personal.moneybook`；默认 CNY；最低 API 26。
- Kotlin、Jetpack Compose/Material 3、Room、MVVM、Coroutines/Flow；账务数据只保存在本机，无登录、服务器、广告、内购、追踪或遥测，不增加 INTERNET 权限。
- 金额使用 `Long` 最小货币单位，禁止 `Float`/`Double` 账务计算或跨币种求和；关联写入事务化；迁移非破坏；转账不计收入/支出；停用或改名分类不删除历史引用。
- 统计、汇总、图表和明细共享过滤与计算口径，父子分类避免重复；文件访问使用 SAF，不申请宽泛存储权限；不记录真实账单到日志，不上传账单、数据库或敏感信息。
- 删除/覆盖重要数据需要确认。不得把未实现或未经验证的功能记录为已完成。
- 正式发布或最终 APK 构建前必须暂停并请用户明确确认正式名称、图标、包名、主题颜色、正式版本号；遵照 `docs/RELEASE_CHECKLIST.md` 记录确认。当前“随心记账”仍为开发临时名称。

## 原交接要求（历史）

1. 仅在用户后续继续任务时查询 run `48977135834` 的最终状态及日志；不重启、不取消已经运行的 Actions。
2. 根据真实结果处理仪器测试问题；通过后检查 JVM 测试、Lint、Debug APK 和 Artifact。不要跳过测试或降低安全要求。
3. 若构建成功，提供第二阶段 Debug APK 的 Artifact 获取方式和详细真机验收清单；记录数据库真实读写、覆盖安装及账单一致性验收结果。
4. 更新本进度、变更日志和交接文档，准确记录结果。开始正式发布或最终 APK 构建前先取得应用身份各项确认。
