# 开发进度

## 第二阶段 test.4（2026-12-13）

- [Actions 运行](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48996965201) 对应提交 `90080b5645ebe71fd54f5e98574827891e1f6979`，build、instrumentation、delivery 全部成功。用户本人审批签名环境。
- JVM 2/2，API 35 KVM 仪器测试 5/5，含 Room v1→v2 迁移；Lint 0 错误、36 条警告。新签名任务读取环境密钥，三个 APK 固定证书检查和 KVM 3→4 覆盖安装及账务保留均通过。
- [下载 Artifact](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48996965201/artifacts/16627140396)，[本机交付件](../deliveries/MoneyBook-0.1.0-test.4.apk)，APK SHA-256 `5d028f00b27a46533ade920c170fd6e7ac7dbfa08647c60038749e0cdb95e91e`。下载包 SHA-256 `40cd4e06762b996b15ab81fa06566915567339583ac46a7b9cf6100af19b8976`。本机已再次核验 APK v2 签名和固定证书指纹。
- 独立 USB 加密副本从重新插入的 U 盘恢复成功，证书指纹及随机数据签名验证通过。签名材料仅保存在 `debug-signing` 环境，仓库级 Actions Secrets 为 0。
- 第二阶段仍待真机验收。通过后再开始第三阶段。

## 第二阶段待真机验收（2026-12-12）

本地账本、账户、分类、收入、支出、转账、账单编辑删除与余额计算已实现。第一阶段真机仅验收了导航。第二阶段按[测试计划](TEST_PLAN.md)验收通过后再开始第三阶段。

## 公开前整改

- 私有仓库的 [Android CI](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48991076964) 对应 `3c9c606`。普通 CI 构建成功，JVM 2/2、API 35 KVM 仪器测试 5/5（含 Room 迁移），Lint 0 错误、36 条警告。交付任务跳过，仅上传三份报告。
- 已清理本机旧构建目录、GitHub 上 3 份旧 APK、2 份中间输入及 37 个缓存，保留当前验收包、报告与 Git 历史。未新增项目许可证。
- Git 历史及此前 13 次运行日志的常见凭据检查未见异常。本机公开证书指纹吻合，原密钥与同机加密副本保留。仓库及环境未配置密钥。独立离线备份、恢复验证、保护规则及云端签名实测均待办，见[交接](HANDOFF.md)。

## 固定签名第二阶段测试版（2026-12-12）

**当前交付**　[下载 0.1.0-test.3](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48986086914/artifacts/16621228768)，Artifact `moneybook-fixed-debug-48984942468`，有效期至北京时间 2027-03-12 22:33。本机文件 `deliveries/MoneyBook-0.1.0-test.3.apk` 已由 Git 忽略。已下载校验 ZIP，解压文件与本机签名文件逐字节相同，共 16,606,637 字节。

- APK SHA-256 为 `35b9952c06c0d70c41526da45933627bdf14da932c0a7e329e3e093505ffc404`。
- 证书 SHA-256 为 `e9fb75db47ec704c92fe8d7a5d74413f3c443cbe3038e0b0ab86c5f8ae0b16d2`。前一版本、当前版本和仪器包均已用 apksigner 验证。最低 API 26，未新增网络或宽泛存储权限。
- [固定签名覆盖安装](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48986086914) 成功。提交 `b73887a` 只用公开签名块与第 11 次 CI 输入还原三份本机签名文件，在 API 35 KVM 空白模拟器执行安装、升级前校验、`adb install -r` 和升级后校验。versionCode 从 2 增至 3。数据库仍在，收入、支出、转账共 3 笔，账户名、分类引用、备注与现金 120.00、银行卡 20.00 的余额均通过断言。未使用手机或已有模拟器实例。


以上覆盖测试基于同一提交的相邻版本。原第 4、9 次安装使用不同证书，无法直接覆盖。未操作用户手机。
