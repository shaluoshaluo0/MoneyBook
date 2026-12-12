# MoneyBook 开发规范

- 产品：随心记账，包名 `com.personal.moneybook`，仅简体中文，默认 CNY，最低 API 26。
- 免费、无广告、无内购、无登录、无服务器；不得申请 INTERNET 权限或加入广告、追踪、遥测 SDK。
- 所有账务数据仅保存在本机。金额用 Long 保存为最小货币单位；禁止用 Float/Double 做账务存储或跨币种求和。
- 架构采用 Kotlin、Jetpack Compose/Material 3、Room、MVVM、Coroutines/Flow；数据库写入需事务化并提供非破坏迁移。
- 分类停用/改名不得删除历史引用；转账是一笔转账，不计入收入/支出。
- 统计图表、汇总和明细必须共享过滤条件及计算口径；父子分类汇总避免重复。
- 文件访问使用 Storage Access Framework，不请求宽泛存储权限。
- 删除或覆盖重要数据需确认；恢复前验证备份；不得记录真实账单到日志。
- 所有界面和项目文档使用简体中文。不得把未实现或未经验证的功能写成已完成。
- 版本升级不得使用 Room destructive migration。依赖版本必须相互兼容并记录。
- 每阶段完成后更新 `docs/PROGRESS.md` 和 `docs/CHANGELOG.md`，如实记录构建/测试结果。
- “随心记账”仅是开发期间临时应用名称。正式发布及最终 APK 构建前必须暂停并取得用户对正式名称、图标、包名、主题颜色、正式版本号的明确确认；未确认不得发布或执行最终 APK 构建。
- 正式发布检查清单见 `docs/RELEASE_CHECKLIST.md`，正式构建前核对并记录确认结果。
- 测试版采用用户确认的本机固定签名。应用包名保持 `com.personal.moneybook`。唯一测试证书 SHA-256 为 `e9fb75db47ec704c92fe8d7a5d74413f3c443cbe3038e0b0ab86c5f8ae0b16d2`。不得上传密钥或密码到 GitHub、聊天、文档、日志、缓存或产物，不得使用云端签名、临时签名或自动生成新密钥代替。密钥不可用或指纹不符时停止交付。
- 新测试版递增 gradle.properties 的 moneybookTestVersionCode，开发版 versionName 为 0.1.0-test.<版本码>。保留 KVM 并行 CI、完整测试及 Lint。确认同一提交的两个任务、构建来源及摘要后，使用 scripts/Sign-TestApks.ps1 签名，并在隔离模拟器上验证覆盖升级。只交付已验签的当前版本。详见 docs/DEBUG_SIGNING.md。正式签名必须独立，正式身份确认要求不变。
- CI 升级验收仅接收从已签 APK 导出的公开签名块和摘要，禁止访问签名私钥。用 scripts/test_signature.py 导出并验证 .github/test-signatures.json，检查“固定签名覆盖安装”工作流和下载的 APK 摘要。普通 Android CI 的中间输入不得作为用户安装包。
