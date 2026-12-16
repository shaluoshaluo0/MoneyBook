# MoneyBook 交接（2026-12-13）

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


## 第二阶段 test.8（2026-12-13，待真机验收）

已交付 [0.1.0-test.8 固定签名包](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49033380868/artifacts/16642140883)。[CI #38](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49032831992) 源码 3400a6e，JVM 11/11，API 35 KVM 26/26，Lint 0 错误 39 警告。覆盖 #4 实测原包 6→7→8 账务与图标保留。test.7 在补充回归中出现重复提交问题，已修复并由 test.8 取代。仅使用 test.8，不卸载、不清除数据。

新增自然月和分币种汇总、三段式记账、自动弹出计算器、秒级日期时间、可展开分类、100 个离线图标和 12 色。Room 2→3 保留旧日期精度。详见[验收报告、摘要和 S24+ 清单](TEST8.md)。等待用户验收，暂停第三阶段。正式发布前仍需确认五项身份信息。

## 历史记录

test.6（版本码 6）已交付。[#32](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49019273823) 对应 `272fda0`，JVM 6/6、仪器测试 16/16。本人已审批 debug-signing，固定签名验签、原包 5→6 KVM 覆盖安装和账务保留检查通过。本次云端签名授权只适用于 test.6。安装包与摘要见[开发进度](PROGRESS.md)。下一步仅做第二阶段真机验收。

升级起点为 #22 的 Artifact `16630296074`，其中 test.5 APK 的 SHA-256 为 `6a690c7ea0f5660b83d40329d298dc581bc027ca8e289275bc2266ee25468bfb`。若原包过期或校验失败，停止交付。不得以相同版本号的重编包替代。


第二阶段固定签名版本 `0.1.0-test.5` 已交付。APK 下载、Artifact ZIP 摘要、版本和证书信息见[开发进度](PROGRESS.md)。test.5 与 test.4 使用相同固定测试证书，可直接覆盖安装。API 35 KVM versionCode 4→5 覆盖安装及账务数据持久化检查通过。

**test.6 真机验收**按[测试计划](TEST_PLAN.md)检查以下项目。

1. 从 Actions Artifact 下载并解压 `app-debug.apk` 与 `SHA256SUMS`，先核对 APK 摘要，再安装。
2. 确认 test.5 已安装且有可识别的账务记录，安装 test.6 时选择更新，不卸载、不清除应用数据。
3. 启动后确认账本、账户、分类、历史收入/支出/转账、备注和余额仍在。
4. 试用底部三项导航、悬浮记账入口、账户与分类管理（二级分类）、日期选择器和 BigDecimal 计算器；核对金额、日期、分类及保存后的列表和余额。
5. 检查编辑、删除确认、转账不计入收支；有异常时记录步骤和现象，避免提交真实账单内容。

验收结果由用户确认后再进入第三阶段；在此之前不开始第三阶段开发。

Actions 运行 #22 第 2 次尝试全部成功，提交 `716e11190df480e15d4701345b19de51c0684c24`。JVM、API 35 KVM（7 项）及 Room 迁移测试通过，Lint 报告已生成；固定证书、versionCode 4→5 KVM 覆盖安装及数据持久化测试通过。人工 debug-signing 审批已完成。

后续测试版递增 `moneybookTestVersionCode`，按 AGENTS.md 和用户授权使用固定签名，不重新生成密钥。

“随心记账”仍是临时名称。正式发布或最终 APK 构建前暂停，按[发布清单](RELEASE_CHECKLIST.md)确认正式名称、图标、包名、主题颜色和正式版本号。



## test.6 金额与日期交互要求

金额输入必须保持 App 内置计算器模式，不能改为系统数字键盘。主体和图标都打开计算器；支持数字直输、四则运算、优先级、退格、清空、等号、确认和取消；BigDecimal 精确计算，校验除零、非法式、溢出和账务金额规则。确认格式化回填两位小数（50→50.00，10÷2→5.00），无需先按等号；重新打开保留金额，取消不变。收入、支出、转账和编辑统一。日期主体和图标都打开日期选择器。UI 仪器测试需保留真实交互覆盖。保持 versionCode 6，完成固定签名及 test.5→test.6 KVM 覆盖数据保留验收后等待真机验收。

## 第五阶段 test.16（已交付，待真机验收）

数据管理统一左箭头。两级环形图同图分色并同步排行，年度一级分类按月汇总直接记账与子分类，共 12 柱。BUG-02 仍未解决，新增内部存储根目录入口。[真机证据、要求与复测步骤](TEST16.md)。
