# MoneyBook 交接（2026-12-12）

## 当前停点

仓库仍为私有，等待用户手动公开。第二阶段使用 [0.1.0-test.3](PROGRESS.md) 真机验收。第一阶段应用由用户自行决定卸载，卸载会清除应用数据。不得代为卸载或清数据。验收通过前不进入第三阶段。

## 公开后

1. 核实公开状态，保护 `main`，限制强推、删除及外部 PR 工作流。日常分支推送由 Android CI 并行执行构建、Lint、JVM 和 API 35 KVM 测试，无需审批或本地模拟器。
2. 将 `debug-signing` 限制到 `main` 分支，仅仓库所有者为 Required reviewers，关闭 Prevent self-review，禁止管理员绕过。先复核规则实际生效，保持环境为空。
3. 等用户提供 U 盘后备份同一测试密钥，在独立介质上完成恢复、指纹和签名验证。禁止重新生成或擅自上传。上述条件满足且用户明确授权后，才可将测试库和密码放入该环境的 `MONEYBOOK_TEST_STORE_B64` 与 `MONEYBOOK_TEST_STORE_PASSWORD`。禁止使用仓库级密钥。正式密钥始终只留本机。
4. 完成配置后才可开启仓库变量 `MONEYBOOK_SIGNING_READY=true`。新交付递增 `moneybookTestVersionCode`（下次至少 4），由本人从受保护的 main 手动勾选交付，复核提交并审批。确认两项 CI 成功、固定指纹、KVM 升级数据及下载摘要后，只交付当前测试版。首次实测仍待完成。

README、AGENTS 和 DEBUG_SIGNING 中的旧版仅本机签名和公开签名块流程用于回溯 test.3，不再向普通构建索取签名输入。个人学习使用，不添加项目开源许可证，保留第三方必要声明。

“随心记账”是临时名。正式发布或最终 APK 构建前暂停，按[发布清单](RELEASE_CHECKLIST.md)确认名称、图标、包名、主题颜色和正式版本号。
