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
