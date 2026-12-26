## 白银账本 1.0.0 功能与授权整改（f180110，待验收）

[公开 CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/51980809150) 两种构建、Lint、包内授权检查通过，Debug 与 Release 单测各 42 项，仪器 80 项。逐名比对 51967670519 无缺项。[目录专项](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/51980809143) 换目录、重启、保留数量、撤销读写授权及历史副本保护通过。连续失效为模拟调用，未完成真实长期运行、重授后自动恢复及正式签名复验。GPT 具体协议与权利边界待核，保留此前风险。

## 白银账本 1.0.0 第三阶段（本地待验收）

正式图标与龙娘鳞片分离；备份目录清理失败时阻止替换事务提交。新增模拟失败用例。正式构建独立执行，私有交接端点尚未配置。旧 Lint 38 与 29 条合并为 19 项。 仅完成静态检查及既有候选反例检查，未构建、未运行 Android 测试或新 Lint，未触发 CI。第二阶段未决风险保留，详见[第三阶段记录](RELEASE_STAGE3.md)。

## 白银账本 1.0.0 第二阶段（本地待验收）

已按授权整理 Apache 2.0 源码许可、第三方声明、依赖清单、美术来源和 README。完成历史签名块、候选包、129 个大型归档和 4 次异常日志的只读复查。美术授权、最终分发声明与正式验收仍待完成，详见[第二阶段记录](OPEN_SOURCE_STAGE2.md)。 本阶段未构建、未运行单测、仪器测试或 Lint，未触发 CI，未发布。

## 白银账本 1.0.0 正式准备

已记录用户确认，基于 9bfcbd3 分离正式身份、图标和版本，启用 R8 和资源压缩。已核对 test.32 原包摘要。新增正式构建检查，尚未验证构建、迁移或签名，未交付。

# 开发进度

## test.32 图表动画与性能

应用源 b837aa3，公开签名记录 cfdec19。保留入场动画和懒加载。两轮各 20 次滚动往返，旧版柱状图和环形图累计各 21 次，新版各 1 次。优化已排序快照的分日汇总及中文搜索，保留增量回读与校准，库版本 6。仅记录正式名称「白银账本」及第二版「紫晶银鳞」方案。

[完整 CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/51325928609) 通过 36 项单测、76 项仪器用例及 Lint（38 条警告，无错误）。[同机对照](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/51319709022)与[系统录屏及销毁压力](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/51325928594)通过。12 次重建和 12 次关闭未复现 SlotWriter 越界，根因未定。早期录屏断连、测试等待超时及最终取证方式见[专项报告](TEST32.md)。明细帧中位数略升，长帧仍在，见[四档性能表](TEST32_PERF.md)。[固定签名升级](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/51367811966)通过 test.31 覆盖、恢复和强停回滚。桌面测试包 SHA-256 为 `2dd4affe8ff272b6b3b79d32881afae80f8835167cd05858ad141181b5b32de2`。未使用真实账本，未构建正式版。

## test.31 性能专项

应用源 87cb2a2，公开签名记录 b8ca002。采用经授权的连接级 TEMP 日志和日期二分，账本仍为第 6 版。十万笔新增到收到快照中位数 615.04 → 26.58 毫秒，修改 610.21 → 26.98 毫秒。首次及校准仍会全量读取。无范围搜索、全部分组有回退，模拟器长帧未消除。

[完整 CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/51098248689) 通过 34 项单测、72 项仪器用例，Lint 40 → 38 条警告，无错误。[同机对照](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/51098248734)首次销毁测试宿主时 Compose 越界，[备份专项](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/51098248795)首次小屏步骤取消，两项原提交重跑均通过。崩溃原因待查。[固定签名覆盖](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/51103365807)通过原 test.30 升级、恢复和强停回滚。桌面测试 APK 摘要 `12ea42981736cff2fb7154d89aa133928bd4b740b9e41227e35c02651f70099f`。未使用真实账本，未构建正式版。详见[专项报告](TEST31.md)、[性能表](TEST31_PERF.md)、[Lint 清单](TEST31_LINT.md)及[正式准备审查](TEST31_RELEASE.md)。

## test.30 发布前稳定性检查

应用源 2f51a5f，公开签名记录 d446413。修复备份保留数量跨目录计算、后台迁移不全和目录失效提示，后台排序与合并明细，移除测试交付包中的预览及测试宿主入口。数据库版本保持 6。[完整 CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/51071153287) 通过 34 项单元测试、68 项仪器测试、Lint（40 条警告）。[备份、十万行系统导入和小屏检查](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/51071153234)及[固定签名升级](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/51074853672)通过。桌面测试包 SHA-256 为 `c903ae93d8de5e0717342b06f57e4f516471b6c3ddfe47e70f865c8ddf42e0b9`。未操作真实账本，未构建正式版。详见[分级审查和未实测范围](TEST30.md)。

## test.29 首次记账、数据安全与性能

无账户时直接引导创建并返回记账。新安装默认跟随系统，保留旧偏好。复用 CSV 解析规则，单文件最多十万笔且不超过 12 MiB。批删分块执行，删除导入批次也校验余额。无数据库结构变化。

应用源 222860a，[完整 CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50861804790) 通过 33 项单元测试、68 项仪器测试及 Lint。[外观与自动备份](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50861804251) 和[固定签名升级](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50865457661)通过。公开签名记录 321b3b8。隔离环境核对 test.28 → test.29 账单及外观、全新安装与恢复。桌面交付包 SHA-256 为 `3b71931321b6e350a7a8c4eeba53c4330627d8e4233dd3783764ce34852dcfef`。运行截图及原始采样在本机 deliveries/test29-final。未操作真实账本。详见[专项报告](TEST29.md)，含性能表、模拟故障与未实测范围。

## test.28 分类管理与账务核对

分类表单按收支、名称、层级、父分类、图标、颜色排列。选中项与添加按钮共用主题色。禁止新挂靠停用分类，保留历史引用。手工记账、编辑、删除和期初余额修改在事务内校验余额范围，防止 SQLite 整数加法超限转为浮点数。新增隔离回归测试和五张截图采集点。test.27 原包加入升级链，[完整 CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50846539101) 通过 33 项单元测试、64 项仪器测试及 Lint。首轮截图发现表单按钮越界，修订后已核对五张 1440×3120 模拟器截图。[固定签名验收](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50850334463) 通过 test.27 原包覆盖升级、隔离数据核对、全新安装及备份恢复。已复验桌面交付包，SHA-256 为 `079bd5978fa6e4c796e97d6c47b155403bbfca08177e962981a2d79362463a9c`。未操作真实账本，未测极大账本新增余额校验耗时。

## test.27 滚动性能专项

以 382c0fb 为基线，保留界面、图片、数据库结构及签名流程。明细分类型复用列表项、按行判断加号避让，大列表在后台筛选与汇总。统计缓存排行榜和绘制参数，复用统计页原图。增加三主题、三档合成数据的隔离窗口帧采样和大列表刷新测试。test.26 原包加入升级链。[完整 CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50830820115) 通过 33 项单元测试、61 项仪器测试和 Lint。[固定签名升级](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50834029997) 通过 test.26 原包覆盖、数据核对、全新安装与恢复。已复验交付包，SHA-256 为 `2b4f00d3786b06760d9a6edacc2e892fef794824a6e98bd156f9bb0e693bc686`。[同机实测](PERFORMANCE_TEST27.md)显示就绪时间缩短，明细长帧和内存仍有风险，未做真机测试。

## test.26 我的页面与明细日期

浅色、深色及跟随系统的我的页按可用高度分配留白，使用纯色背景和彩色图标。白银龙娘沿用原布局。明细复用统计年月滚轮，保留本月、本年。增加主题截图和滚轮测试，覆盖安装链加入 test.25 原包。数据库与账务逻辑未调整。[Android CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50811308861) 的构建、单元测试、Lint 和仪器测试全部通过，已核对五张 1440×3120 模拟器截图。原本机固定签名经[覆盖安装验收](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50814276518)通过，包括 test.25 原包升级至 test.26 和独立全新安装。交付包已复验，SHA-256 为 `76da89c7811936be982d2f22cabcee414963be2197bb8f2690a909d3f561153a`。

## 2026-12-21 test.25 明细日期范围

明细支持月度、年度、全部、自定义日期。本月和本年按钮可快速返回当前周期。自定义日期复用统计页起止选择器，包含首尾两天，确认后更新列表和汇总。年度左右按钮按年切换。
新增明细日期界面测试与截图点。提交前通过差异格式检查，构建、设备测试与截图待 CI 验证，未签名交付。

## 2026-12-19 test.24 日期选择与备份入口

目录实测脚本改为使用保留的根目录入口，继续核对切换、取消、重启和备份 ZIP 落点。

明细和统计共用自适应大字日期控件，移除下箭头，保留前后切换和明细时间范围。月度统计用年月双滚轮，年度统计用年份单滚轮。取消不改筛选。自动备份设置仅保留在数据管理。合并两个调用相同选择器的按钮，Android 10 及以上沿用内部存储根目录入口，旧系统保留系统目录选择器。

[分支验证](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50386693726) 通过 31 项单元测试和 59 项 Android 16 模拟器测试。构建初次解析 KSP 失败，原依赖重试成功。Lint 0 错误、41 条警告。截图 19、20 为两个滚轮。更新升级验收基准至 test.23 原包。待本机固定签名、覆盖安装和三星实机验证，未确认 One UI 目录选择器表现。

## 2026-12-18 test.23 白银龙娘界面更新（待本机签名与真机验收）

沿用现有账务、存储和统计逻辑。增加计算器初始态、算式和分类排行截图检查。隔离模拟器窗口调整为 1440 × 3120、560 dpi。未调整权限、依赖、签名身份或备份格式。

- 通过 [分支 Android CI #91](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50280659353)，源码 0252cc264867d2a59271246f3fdf1d3f927219b2。JVM 31 项、API 36 仪器 59 项通过。Lint 0 错误、41 条警告。导出的 Room 3 至 6 结构与 test.22 主分支 #87 逐份比对相同。
- [模拟器原始截图 #91](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50280659353/artifacts/17220521131) 采用 Pixel 7 配置、手势导航、内存测试账单。01 后追加两笔模拟支出供图表使用，09 再验证五位数。16、17 为计算器初始与输入状态，18 为分类排行榜。首屏环图旁最多列四项，完整排行按所选收支类型展示，保留零金额分类和二级明细。
- #88 修正列表避让范围的类型推断。#89 截图发现计算器底栏越过手势区，改用表单内面板和固定操作栏，并调整备份状态读取。#90 验证底栏可见，修正弹层打开时的读屏隔离测试，继续核对支出默认选中和关闭后的两种账单类型。
- 覆盖安装脚本已将 test.22 [原交付包](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50101095135/artifacts/17137033846) 纳入升级路径，目标版本为 test.23。已核对原 ZIP、原 APK 摘要与上次公开签名记录，检查 YAML 和 Shell 语法。实际覆盖测试需在本机完成签名后触发。
- 本次结果未包含 Windows 本机固定签名、签名覆盖安装、Galaxy S24+ 真机和三星键盘验收。未生成正式版。

## 第五阶段 test.15 目录诊断版，BUG-02 未解决

[对照测试说明与验证边界](TEST15.md) · [下载已验签 APK 压缩包](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49115233189/artifacts/16676447592)

源码 b6db3c7，公开签名 60a5886。test.14 的三次快速成功回调无法追溯到具体系统请求码。test.15 逐次隔离请求，记录实际启动与返回，用户确认后再授权。调试入口在我的 → 数据管理 → 目录选择对照测试。JVM 24 项、仪器 52 项通过，Lint 0 错误、41 警告。API 35 模拟器独立 A/B 等待与取消、换目录、重启写入及固定签名覆盖和全新安装通过。未复现无操作成功返回，等待 Galaxy S24+ 复测，不进入第六阶段。

## 第五阶段第二轮 test.14 待 Galaxy S24+ 复测

[测试报告和本机诊断步骤](TEST14.md) · [已验签安装包](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49112191435/artifacts/16674953582) · [构建和测试](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49105412208) · [系统选择器实测](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49105412203) · [覆盖及全新安装](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49112191435)

源码 97c5478，公开签名记录 abbf704。标准 CSV 按类型修正金额方向，查重前处理，显示实际导入的修正数。本机预览两份原始 CSV 均可导入 923 笔，标准修正 2 笔、简易 0 笔。BUG-02 重新标记为未解决，One UI 根因尚未确认。改为无初始 URI 的系统目录请求，增加授权、保存与写入诊断。API 35 模拟器已实测切换目录、原文件保留、取消、进程及设备重启后的 ZIP 写入。JVM 24 项、仪器 52 项通过，Lint 0 错误、40 警告。固定签名覆盖、全新安装和跨安装恢复通过。等待三星实机和定时任务复测，不进入第六阶段。

## 2026-12-13 第五阶段 test.13 待 Galaxy S24+ 验收

[整改报告及真机清单](TEST13.md) · [下载已验签测试包](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49101832636/artifacts/16671516156) · [构建和测试](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49101001664) · [覆盖及全新安装](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49101832636)

源码 5e69206，公开签名记录 23ff5e5。统计主页恢复三项共用底栏，数据管理全宽滚动，备份目录保存后启用，恢复及清除可选备份，文件按应用标签命名并展示实际位置。修复个位数小时，Excel 与公式保护选项按映射显示。本机只读预览简易 923、标准 921，标准另有两行类型与符号冲突。JVM 24 项、仪器 51 项通过，Lint 0 错误、41 警告。固定签名覆盖、全新安装及跨安装恢复通过。三星文件选择器重选、重启授权、实际定时轮换及中断恢复待实测。暂停第六阶段。

## 2026-12-13 第五阶段测试版已交付

[下载 test.12 固定签名包](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49090008636/artifacts/16665908365) · [主分支 CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49089267614) · [固定签名覆盖安装](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49090008636)

源码 6f279d1，公开签名记录 3448859。JVM 23 项、API 35 仪器 48 项通过，Lint 0 错误、39 警告。test.11 原包覆盖至 test.12、独立全新安装、跨模拟器备份恢复和批次清理均通过。仅在模拟器执行，等待 Galaxy S24+ 真机验收，暂停第六阶段。

APK 为 17,159,263 字节，较 test.11 增加 212,992 字节（208 KiB）。下载包内 app-debug.apk 与本机验签文件逐字节一致，仅一个签名者。APK SHA-256 为 `39a056d8634f3ef57830785dce79d826e6e5c0a56defa6084272f895e43f633a`。

## 第五阶段独立分支验证

[6f279d1 双任务 CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49087076417) 成功。JVM 23 项、API 35 仪器 48 项通过。Lint 0 错误、39 警告，按规则和源文件核对无新增。Room v5 导出结构已比对。

[第五阶段开发记录、限制及验收清单](TEST12.md)。验证分支 b787cc5 的 JVM 19 项通过，Lint 0 错误、39 警告。独立模拟器跨安装恢复检查已通过。

## 5.2 来源结构

新增 Room 4→5 增量迁移及来源外键。使用 v4 导出结构和 Python SQLite 验证建表、旧账户无来源、改名保留来源和删除级联通过。Gradle 8.9 下载超时，尚未进行 Room 实机迁移、JVM、Lint 或仪器验证。

## 2026-12-13 第五阶段启动

第三阶段已验收，第四阶段并入第三阶段，高级统计暂缓。转账已取消。以 test.11、Room v4 为基线，开发 CSV、批次管理、未加密完整备份恢复、定期备份与清空。第六阶段暂不开发。以下旧计划及验收状态以本节为准。

## 收支整改 test.11（2026-12-13，待 Galaxy S24+ 真机验收）

[固定签名包](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49075303636/artifacts/16660430207) · [整改报告、测试与真机清单](TEST11.md)

已移除转账功能，新增及编辑只支持支出和收入。Room v4 保留收支，旧库中不支持的记录仅在本机封存，不计入余额。余额为期初加收入减支出，统计结余不含期初。第三阶段统计回归通过。源码 de71e50，JVM 15/15、API 35 44/44，Lint 0 错误 39 警告。固定签名连续升级及独立全新安装通过。16,946,271 字节，较 test.10 减少 16 KiB。窄屏明细浮钮等原布局未调整，待真机反馈。暂停其他整改和第四阶段。

## 第三阶段 test.10（2026-12-13，待 Galaxy S24+ 真机验收）

[固定签名下载](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49068095318/artifacts/16656992192) · [开发报告、统计口径及真机清单](TEST10.md)

基于 test.9 实现月度、年度、自定义、账户币种过滤、收支趋势、分类环图、排行及分期账单。直接账单归未细分，排除转账。Room v3、依赖和权限不变。源码 fcd20cf，JVM 15/15、API 35 41/41，Lint 0 错误 39 警告。已验签、连续升级及独立全新安装通过，增加 96 KiB。后续等待真机反馈，不进入第四阶段。


## 第二阶段整改 test.9（2026-12-13，待真机验收）

[下载固定签名测试包](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49059999417/artifacts/16653890151) · [整改报告、测试结果与三星验收清单](TEST9.md)

计算器固定双行，支持直接选父类。分类可移动或同类迁移后删除，账户删除受余额和双向记录保护。明细按日保留时间顺序和分币种汇总。Room v3 不变。源码 6b1f5ff 的 #48 JVM 11/11、仪器 37/37，Lint 0 错误、39 警告。固定签名 #5 连续覆盖及独立全新安装通过。仅交付 test.9，等待用户确认，不进入第三阶段。


## R5 截图复核

#46 的 R10、R13、R15 截图过早。补充对话框可见断言后再采集。窄屏短金额尽量与分类同排，路径最多显示两行。

## R5 验收准备

R4 #46 双任务成功，37 项仪器测试通过。固定签名验收链追加 test.8 原包和 test.9，并增加独立模拟器空库与启动验证。待最终 CI、验签和安装验证。

## R4 金额约束

#45 仍为 36/37。金额使用实测宽度并留出取整空间，增加实际排版参数诊断。

## R4 大额排版复测

#44 仪器 36/37，长金额布局溢出断言失败。统一测量与绘制的样式和字距，预留额外宽度，保留原始断言。

## R4 复测

#43 仪器 35/37。修复图标窗口采集焦点和懒列表未滚到第三笔的问题，保留币种和金额断言。

## test.9 R4

R3 #42 双任务通过，35 项仪器测试通过。R4 明细改为分类路径、账户、可选备注和 28sp 金额，空间不足时分行缩放，混合币种按时间顺序标识币种。日期断言改查分组和编辑页。待云端复测。

## R3 复测

#41 编译成功，JVM 11/11，仪器 34/35。R16 采集时 Espresso 等待被遮挡的主窗口获取焦点，改为直接绘制模拟器中已显示的菜单窗口。

## test.9 R3（2026-12-13）

R2 [#40](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49046516020) JVM 11/11、仪器 28/28。R3 取消分类、账户的启停操作，保留 Room v3 兼容字段。空账户可确认删除，任何收支或双向转账引用均阻止删除。有子项时先处理子项，关联分类必须同类迁移且事务内复核。移动保留 ID，有历史账单先确认，同级同类型重名拒绝保存。旧停用断言改测删除保护和历史可编辑性。新增回滚、重开及管理交互测试，待云端验证。

## test.9 R2（2026-12-13）

R1 [#39](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49045707874) JVM 11/11、仪器 27/27，计算器五张窗口均为 320 × 480，边界断言通过。R2 点击父类同时选择和展开，重选已选父类可收起。账单只引用实际所选分类 ID。将原拒绝新增父类账单的断言替换为直接写入、双向编辑和计数验证。待云端测试。

## test.9 R1（2026-12-13）

算式和预览各固定为一行，保留错误提示与原键位。增加横向滚动、弹窗及全部键位边界一致性断言，待本次推送的云端测试。

## 第二阶段 test.8（2026-12-13，待真机验收）

已交付 [0.1.0-test.8 固定签名包](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49033380868/artifacts/16642140883)。[CI #38](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49032831992) 源码 3400a6e，JVM 11/11，API 35 KVM 26/26，Lint 0 错误 39 警告。覆盖 #4 实测原包 6→7→8 账务与图标保留。test.7 在补充回归中出现重复提交问题，已修复并由 test.8 取代。仅使用 test.8，不卸载、不清除数据。

新增自然月和分币种汇总、三段式记账、自动弹出计算器、秒级日期时间、可展开分类、100 个离线图标和 12 色。Room 2→3 保留旧日期精度。详见[验收报告、摘要和 S24+ 清单](TEST8.md)。等待用户验收，暂停第三阶段。正式发布前仍需确认五项身份信息。

## 历史记录

## 第二阶段 test.6（2026-12-13，待真机验收）

- [交付运行 #32](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49019273823) 对应 `272fda0c0b7a8f550ed6106f1be244275275e205`。已核对本人审批记录，build、instrumentation、delivery 均成功。JVM 6/6、API 35 KVM 16/16，无跳过。Lint 0 错误、38 条警告。
- 本次签名输入 ZIP 摘要 `a27a724dbb774792d2a860af506d33b88f1cf2a615c08d8c83b85ff4c1bdf312`。工作流核对来源、摘要、包名、版本及证书。从 #22 的 test.5 原包安装并写入测试账务，原地升级至 test.6。升级前后各 1 项通过，原数据库、两个账户、三笔收支和转账、备注、分类关联、余额 120.00 和 20.00 均通过检查。
- [下载 test.6 固定签名 APK 和 SHA256SUMS](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49019273823/artifacts/16635244383)。本地交付件 `deliveries/MoneyBook-0.1.0-test.6.apk`。包名 `com.personal.moneybook`，版本 `0.1.0-test.6`，版本码 6。已复核以下 SHA-256。
  - APK 为 `e9879489dba1ac26b6e89a79e94d9e6feda3ca31bedfe7b140127f99927b0ab3`。
  - 固定测试证书为 `e9fb75db47ec704c92fe8d7a5d74413f3c443cbe3038e0b0ab86c5f8ae0b16d2`，v2 与 v3 一致。
  - 交付 ZIP 为 `c6d4fe8844d65b0c4ee1ca18b53911a56a5d2ce85e9b5fe8b42cd7790cb2ab8f`。
- 等待用户真机覆盖验收。第二阶段验收通过前不进入第三阶段。

### 日期交互排查

- #26 的重复字符串转换已修复。[#27](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49014653922) 和 [#28](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49015252166) 构建通过，仪器测试均为 8/9。下载并核对两份报告的 SHA-256，首次点击日期主体后“确定”均已可见。#27 第 75 行未找到日号文本，#28 第 80 行按无障碍描述未找到可见日期格。
- [#29](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49016133163) 对应 `9528960`。JVM 5/5，Lint 0 错误、38 条警告，仪器测试 8/9。Material 3 1.3.1 日期格在合并语义树中暴露完整日期 Text。两个入口均记录到 `Tuesday, December 15, 2026`、`OnClick` 和 `Selected = true`。取消、确认回填通过。第 96 行等待“账单已保存”超时，报告未证明是否写入成功。
- [#30](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49016892156) 对应 `0035d9a`。构建通过，仪器测试 9/9。进入表单时收起可能挡住底部按钮的上一页提示。自动化检查账户对话框关闭、旧提示消失、保存按钮可用、返回明细和成功提示。保留原有金额、日期和重开验证。
- [#31](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49018124695) 对应 `272fda0`。JVM 6/6、API 35 KVM 16/16（8 项日期、1 项计算器、7 项账务及数据库检查），Lint 0 错误、38 条警告。两次保存场景均测得原提示区包含保存按钮中心，旧提示消失后成功写入。已通过独立 Room 回读、重建后编辑及跨时区测试。详见[测试计划](TEST_PLAN.md)。

- 金额主体和计算器图标均打开自定义 BigDecimal 计算器；日期主体及图标均打开 Material 3 日期选择器。
- 已增加真实 Compose UI 仪器测试，覆盖金额主体/图标、计算器精确回填与取消、日期主体/图标、确认及账单保存。versionCode 6，Room 结构不变。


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

- 当时的 [Android CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48991076964) 对应 `3c9c606`。普通 CI 构建成功，JVM 2/2、API 35 KVM 仪器测试 5/5（含 Room 迁移），Lint 0 错误、36 条警告。交付任务跳过，仅上传三份报告。
- 已清理本机旧构建目录、GitHub 上 3 份旧 APK、2 份中间输入及 37 个缓存，保留当前验收包、报告与 Git 历史。未新增项目许可证。
- Git 历史及此前 13 次运行日志的常见凭据检查未见异常。本机公开证书指纹吻合，签名材料只由用户本机管理。公开前整改详情见[交接](HANDOFF.md)。

## 固定签名第二阶段测试版（2026-12-12）

**交付 0.1.0-test.3**　[Artifact](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48986086914/artifacts/16621228768)，本机文件 `deliveries/MoneyBook-0.1.0-test.3.apk` 已由 Git 忽略。

- APK SHA-256 `35b9952c06c0d70c41526da45933627bdf14da932c0a7e329e3e093505ffc404`；证书 SHA-256 `e9fb75db47ec704c92fe8d7a5d74413f3c443cbe3038e0b0ab86c5f8ae0b16d2`。
- 固定签名 KVM 2→3 覆盖安装及账务持久化通过；原始第一阶段安装证书不同，不能直接升级。细节见[签名交接](DEBUG_SIGNING.md)。

## 5.3 CSV 基础层（待验证）

新增模板生成、严格解码、引号和换行处理、歧义及 Excel 日期解析、金额检查及 JVM 测试。尚未运行，未接入界面。

5.4 已接入数据管理入口、模板保存和当前账本筛选导出代码。待 CI 验证，尚未交付。

5.5–5.6 新增导入预览、映射、事务写入、批次清理代码。第一轮 a5f1d89 的构建任务已通过，仅覆盖基础层。新界面及事务尚未验证。

5.7–5.10 开发中。增加 ZIP v1、逻辑快照校验与事务恢复、定期任务和清空确认。使用系统 JobScheduler，新增重启恢复任务权限，无网络权限。a5f1d89 双任务通过，13aeb24 导出页 Lint 失败，改用 LaunchedEffect 后待复测。

验证分支 b787cc5 的 48 项仪器测试通过，含跨批次保护、清空取消和 1 万、5 万笔合成测试。详见 TEST12.md。调整深色背景与模板排列，补充损坏 ZIP 测试。

## 第五阶段 test.16（已交付，待真机验收）

数据管理统一左箭头。两级环形图同图分色并同步排行，年度一级分类按月汇总直接记账与子分类，共 12 柱。BUG-02 仍未解决，新增内部存储根目录入口。[真机证据、要求与复测步骤](TEST16.md)。

## 第六阶段启动（2026-12-16）

用户确认启动第六阶段。第五阶段 test.16 已反馈目录可更换，整体验收仍待确认，选定目录后自动保存留待以后。此前暂停第六阶段的记录为历史状态。

- 6A 周期账单从「我的」管理，每周、每月、每年到期自动入账，短月取末日，漏记按原日期全部补齐，通知可开关。
- 6B 保留功能和导航，采用精致轻量设计，青绿色预览，收入绿、支出红，浅色、深色和默认跟随系统，丰富动画。明细支持简洁搜索与高级筛选，环形图占比放在图外。
- 6C 全面测试与修复。6D 发布准备，正式身份五项仍需另行确认。
- 本次仅实现到期日期计算和极小占比格式。规则存储、事务去重、任务调度、通知、备份恢复及界面接入均待开发。
- 已编写单元测试。Gradle 因未设置 JAVA_HOME 且 PATH 中没有 java 无法启动，未执行测试、Lint 或打包。

### test.17 开发分支（待验证）

- Room v6 新增周期规则与下次期次，v5 非破坏升级。每批最多 64 笔，在同一事务中写入并推进进度。完整备份写入 v6，兼容读取 v5。删除规则保留历史账单。
- 每周、每月、每年按首次日期和本地时间执行。安卓后台调度可能延后，重新打开应用时补记。暂停后恢复会补记期间各期。通知默认关闭。首版未提供终止次数与结束日期设置。
- 已接入主题选项、收支配色、统计图入场动画、明细关键词和组合筛选。搜索默认跨月，汇总按币种分开。未完成全部视觉与动画细节。
- 本机用已有 JRE 17 和 Kotlin 1.9.23 做独立逻辑检查，月末、闰年、周补记、小占比、分类筛选及币种分组通过。未据此认定安卓构建或完整测试通过。未新增依赖。

### test.17 开发分支验证（2026-12-16）

首轮 #71 仪器 54 项通过，JVM 旧测试仍将格式 6 视作无效而失败。改用格式 7 验证拒绝未知版本，增加 v5 备份读取、搜索组合测试及周期金额溢出保护。开发分支 codex/phase6-test17 的源码 d068a4a 在 [Android CI #72](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49804554376) 两项任务均成功。JVM 31 项、API 35 模拟器 54 项通过，包含并发补记、恢复防重及旧格式读取。Lint 和 Debug 构建通过，未核对警告数。未合入主分支、未签名交付、未验证固定签名覆盖升级或真机后台执行。界面及动画仍需对照效果图逐项完善。正式发布身份未确认。

### test.17 已交付，待真机验收（2026-12-16）

首次固定签名升级在 test.12 因测试程序引用仅 v6 存在的迁移方法失败。按安装版本选择迁移方法后重新构建与签名。最终源码 3778196，公开签名记录 5746462。[Android CI #74](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49809231541) 两项任务成功，JVM 31 项、API 35 仪器 54 项通过，Lint 0 错误、41 警告、1 条提示。输入归档 17006886591 及三份输入摘要已核对。

[固定签名覆盖安装 #14](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49811488044) 在隔离模拟器上从 test.6 逐版验证至 test.17，包含 test.16 原包。全新安装与跨安装恢复通过。[交付归档](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49811488044/artifacts/17007601667) SHA-256 为 56ba06df394e749ccd75c70703a7ed5973885530a2a9c23471dbf320fcfc02eb。内含 APK 17,290,335 字节，SHA-256 为 b2f4dcc382189c58a54807157e98553f8e8be21a2aeb39ed6bd307f3a7121739，与本机签名包一致。唯一固定测试证书、v2 和 v3 验签通过。Galaxy S24+ 后台调度、通知与界面仍待体验。第五阶段整体验收未确认。

## 白银龙娘主题 test.18 已签名交付

明细、统计、我的和记账页面接入银白浅紫配色、独立角色 WebP 和圆角控件。收入绿色、支出红色，统计图使用淡紫、浅蓝和浅粉。我的页面显示实际账本名并直达自动备份设置。白银龙娘使用浅色，保留原外观选择。记账沿用原计算器和保存流程。

Room v6、账务计算、分类账户、CSV、备份恢复及周期记账逻辑保持不变。升级脚本增加 test.17 原包及摘要校验。首次 CI 发现统计返回入口和颜色重复，已修复并通过复测。

[Android CI #76](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49875019379) 的 build、instrumentation 均成功。源码 dce6b3b，JVM 31 项、API 35 仪器 54 项通过，Lint 0 错误、41 警告。普通 CI 输入归档 SHA-256 为 758cbc3e674d5a1ea504a81aa9e6c85961ee4a0ac6c169d3e861e2bbe3aaa23b。

[固定签名覆盖安装 #15](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49877464337) 通过 test.6 至 test.18 逐版升级、全新安装和跨安装恢复。已下载[验证归档](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49877464337/artifacts/17037770857)，归档 SHA-256 为 cc1ccaab21f601bf16f6939bb9c5a53737a9f629d63a9f34a666f0e327a2d6fe。APK 为 17,573,302 字节，SHA-256 为 f008e24e2d01e92432984f42a8a014392ff2e2ddc673fa5fb813da4cd4ef40de。单一固定证书 v2、v3 验签通过。

本机签名包位于 deliveries/MoneyBook-0.1.0-test.18.apk。模拟器验证使用 API 35，Galaxy S24+ Android 16 的实际布局、视觉与交互仍待真机验收。正式发布身份五项尚未确认。

## test.19 白银龙娘界面与账单多选（已验签交付）

三个主页取消顶部大标题，统计首页取消右上返回入口，分类下钻保留返回。明细月份与搜索、账本信息分别合入插画区域。记账使用原图背景，趋势保留双色柱状图和点按金额，分类环形图沿用原统计数据。

明细长按选择，单选可编辑，删除需确认数量。仓库在同一 Room 事务内核对账本并逐条删除，任一失败回滚。Room v6、权限、CSV 和备份逻辑未改。新增多选及回滚回归用例。保存提示移出账单操作区，金额为悬浮按钮留出间距。

[主分支 CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49887107100) 源码 e707239，JVM 31 项、API 35 仪器 55 项通过，Lint 0 错误、41 警告，Room v6 导出结构一致。公开签名 237d40e，[隔离升级](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49889424706) 通过 test.6 至 test.19 逐版覆盖、全新安装和跨安装恢复。已核对下载归档和 APK 摘要、单一固定证书及 v2/v3 签名。APK 共 17,589,686 字节，SHA-256 为 c033198a6e07c8464c652066b3d3bc39705f36096e38978cd1518c4ce205f6d7。已复核模拟器截图，Galaxy S24+ Android 16 待真机验收。

## test.20 记账单栏布局（待用户验收）

移除记账表单左侧人物背景，保留银白淡紫底色、全宽单栏及四列分类。补充记账全页、分类选中及备注输入后的窗口截图，沿用 B01 支出和 B03 收入。未改数据库和账务逻辑。本机缺少 Java。[远程提交 a5f6f76 的 Android CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49901939239) 已通过 Debug APK 编译、单元测试、Lint 和 API 35 仪器测试。已核对截图归档摘要和五张 320×640 模拟器窗口原图，右上角小人物仍保留，未验证三星真机，未签名交付。

## test.21 白银龙娘六屏调整（已验签，待用户视觉验收）

明细和我的复用居中龙娘横幅、静态城堡与已有 WebP，记账页去除全部角色装饰。明细移除余额展开区，账户管理保留实际余额。范围面板支持本月、今年、全部和指定年月。明细汇总、分组及账单共用筛选结果，人民币按 ¥ 和千位分隔显示，外币独立汇总。搜索沿用独立的历史和高级筛选范围。长按后使用专属操作栏，保留单选编辑、批量删除确认与事务回滚。统计保留双色柱状图、环形图与下钻。记账保留自动计算器、秒级时间和防重提交，分类在金额上方，键盘弹出时滚动至账单字段。周期账单继续使用自身返回栏。未改账务存储、Room v6、权限或签名身份。

### 验证记录

- 首轮 #82 编译发现嵌套作用域错误，#83 修正后有一项删除用例未区分两个取消按钮。#84 的 58 项仪器测试通过，但原图显示键盘弹出后金额部分裁切，已调整滚动并在 #85 重验。
- [Android CI #85](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50071283545) 源码 b145bafcd1a12c54df88bbd61b513a6335b47761。构建与仪器任务均成功，JVM 31 项、Android 16 仪器 58 项通过，Lint 0 错误、42 警告（含已移除头像入口的未用素材）。已对比导出 Room v6 与仓库基线。覆盖范围含自然年及搜索、五位数和极大金额、删除取消及回滚、收支与子分类、统计图表和下钻、CSV、备份及迁移。
- [原始截图归档](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50071283545/artifacts/17124683808) 使用 API 36、1080×2340、420 dpi、手势导航的隔离模拟器，使用内存 Room 模拟账单。第 01 张之后增加两笔模拟支出以验证多日趋势，第 09 张再调整金额。第 10 张使用系统软键盘。另测 320dp 宽、1.2 倍字体金额和 1.5 倍字体小屏保存。三星 SM-S9260 真机、三星输入法、其他系统密度及极端字号组合未逐一验证。现有角色图与参考图动作和分辨率不同，城堡是静态绘制，分类较少时仍留有展开空间。
- [固定签名覆盖安装 #17](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50073468766) 公开签名记录 3f35127，使用项目固定测试证书，在两个独立 API 35 模拟器通过逐版覆盖、全新安装和跨安装恢复。test.6 至 test.19 为原交付包，版本码 20 是同一源码重编的过渡包，test.20 未曾签名交付。未在真实账本上执行删除或恢复。
- [已验签测试版](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50073468766/artifacts/17126486035) 0.1.0-test.21，17,622,454 字节，SHA-256 为 04c5c6c3fa682ea0604c5ba1d0135b6bda514da9f780267e8a25111addad79a0。已核对构建输入、归档及 APK 摘要，v2、v3 均通过且仅一个签名者。按未签名输入同口径比较，test.20 的 17,585,590 字节至 test.21 的 17,618,358 字节增加 32,768 字节。仅测试版，未正式发布。

## 2026-12-18 test.22 六项反馈调整（已验签，待真机及视觉验收）

基于 test.21，源码 [a40a66a](https://github.com/shaluoshaluo0/MoneyBook/commit/a40a66acb79e7910c0c5ebb13d79e2a16e91ad68)。测试分支 [Android CI #86](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50089819137) 和 [目录实测 #6](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50089819156) 成功后快进到 main。未改账务、数据库、CSV、备份格式、应用身份、权限或依赖。

- 明细移除底部城堡，加号悬浮，列表末尾预留可滚动空间。统计自定义起止日期单独点击，与年份左侧对齐，切换栏保持原位。
- 我的使用两张参考图重新生成独立星空横幅，右手按确认稿修正，头像从已有微笑头图裁圆，七项菜单下保留城堡。插画与参考图有细节差异，待用户验收。记账每行五项，按四行分配常规视口，子类复用分类图标，文字允许换行，数据少时不补位。
- Android 10 及以上两个目录入口共用主存储卷选择请求，旧系统保留标准目录选择。用户确认后校验持久读写授权和文件创建能力，点击“保存设置”才切换目录。移除诊断与对照页面、路由及旧请求宿主。拒绝无效结果及授权，不变更旧设置。
- [main Android CI #87](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50097811774) 构建和仪器任务均通过。JVM 31 项、Android 16 仪器 59 项通过，含无授权返回、授权失效、日期对齐、末笔位置、分类展开滚动、小屏大字和键盘保存。Lint 0 错误、41 条警告、1 条提示。导出 Room 3 至 6 的 JSON 与仓库一致。
- [main 目录实测 #7](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50097812029) 在空白 API 36 模拟器通过。根目录重选取消保留 A，主按钮更换到 B，主动触发到期的系统任务与立即备份分别写入 B。进程重启、取消重选及设备重启后继续写入 B，换回 A 后 B 内四份 ZIP 摘要不变。检查了 ZIP 完整性。未等待自然调度周期，未在三星 S24+ 上复现闪退或测试 One UI 选择器、三星键盘。
- [截图来源 #86](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50089819137/artifacts/17133253572) 与 main 源码一致。Pixel 7 配置、Android 16、1080×2340、420 dpi、手势导航，隔离测试数据。选取 15 张设备原图与两张多分类组件测试窗口，后者为模拟分类。本机整理后的截图 ZIP 摘要 6de79b12135217ca0dbb661a64e18072026da96c3be3ce0107e369224b6bdd32。
- 公开签名记录 088d09b。[固定签名覆盖安装 #18](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50101095135) 在隔离 API 35 模拟器验证 test.6 至 test.19、test.21 原包至 test.22 的覆盖及数据保持，另测全新安装与跨安装恢复。test.20 未签名交付，跳过该版本。构建输入、公开签名块还原结果和下载产物均已核对。仅交付 [0.1.0-test.22](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/50101095135/artifacts/17137033846)，18,093,491 字节，单一固定测试签名，v2 和 v3 通过。APK SHA-256 为 `1d5ce296451f287773587da7d13fb16a5e7f920d5d3e3c3bf617939da0284927`。未正式发布。

## 正式候选包验收准备

应用源码 ab4787c 的 Release 构建、单测及 Lint 步骤通过，正式 Lint 29 条警告。已验证本机独立证书、加密副本及 v2/v3 签名。原候选含额外 ZIP 条目，已改用保留对齐的候选，公开签名块复原摘要一致。Windows 软件模拟未启动成功，新增私有 CI 隔离迁移检查。尚未交付，详见 [验收记录](SILVER_1.md)。

## 暂停正式交付

应用源码完整 CI 通过。仓库实际公开，隔离迁移跳过，撤回正式候选公开签名块和远端未签名归档，停止重复上传。历史残留及未验收范围见 [验收记录](SILVER_1.md)。未打标签或交付。
