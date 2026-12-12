# MoneyBook 交接（2026-12-13）

第二阶段固定签名版本 `0.1.0-test.4` 已交付。APK 在 `deliveries/MoneyBook-0.1.0-test.4.apk`，摘要与测试结果见[开发进度](PROGRESS.md)。等用户完成[真机验收](TEST_PLAN.md)后再进入第三阶段。

云端签名现已通过本人审批、固定证书校验、KVM 同签名升级和数据库保持测试。密钥只保存在 `debug-signing` 环境，无仓库级密钥。U 盘独立加密副本已通过恢复、指纹和签名验证，恢复口令由用户分开保管。正式密钥仅在本机。

后续测试版递增 `moneybookTestVersionCode`。从 main 手动运行并勾选交付，检查两个基础任务通过后，在 `debug-signing` 本人审批。只交付通过证书、KVM 升级和下载摘要验证的 Artifact。普通提交持续运行 JVM、Room、迁移、Lint 和 KVM 测试，无需本地模拟器或人工审批。

“随心记账”仍是临时名称。正式发布或最终 APK 构建前暂停，按[发布清单](RELEASE_CHECKLIST.md)确认名称、图标、包名、主题颜色和正式版本号。
