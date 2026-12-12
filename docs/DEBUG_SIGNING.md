# 第二阶段覆盖安装与测试签名

## 现行规范（2026-12-12）

用户确认个人私有仓库没有 Required reviewers，最终选择保留 CI 全部自动检查、仅在本机签名、密钥不上传。无需配置 GitHub Secrets。不得改为仓库密钥或借公开仓库规避限制。后续只使用此开发测试证书，正式发布另行管理。

| 项目 | 固定值 |
| --- | --- |
| 应用包名 | com.personal.moneybook |
| 测试证书 SHA-256 | `e9fb75db47ec704c92fe8d7a5d74413f3c443cbe3038e0b0ab86c5f8ae0b16d2` |
| 签名 | RSA 3072，独立 PKCS12，本机用户专用 |
| 版本 | gradle.properties 的 moneybookTestVersionCode，本次目标 8，versionName 由 0.1.0-test. 加版本码组成 |

密钥位于当前用户本机应用数据目录下的 MoneyBook / Signing / TestV1，文件权限仅限该用户，随机密码由 Windows DPAPI 保护。工作目录之外的 Recovery 子目录内有已验证的加密本机副本。原库与副本已各自对一次性样本完成签名和验签。用户选择稍后接入离线介质，目前没有独立离线备份。更换用户或重装系统可能导致 DPAPI 密码不可恢复。不要删除原用户配置或仅复制加密库就认定可以恢复。

备份时使用用户提供的独立介质，由用户在本机安全输入单独的恢复口令，将同一私钥重新加密导出，另行保存口令。重新导入离线副本后核对公钥证书与签名能力，再安全弹出介质。严禁通过聊天、终端历史、截图、Git、日志、缓存或 Artifact 传递密钥、口令或其编码。

### test.8 交付差异

普通 CI 仅在主分支推送时产生本机签名输入。已取消 test.6 的一次性云端签名流程。保留原有三份输入和本机逐份验签。实际 KVM 升级起点固定为 [#32 已交付的 test.6](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49019273823/artifacts/16635244383)，不安装本次重编的 previous。先验证 ZIP、原包 SHA-256 及固定证书。公开签名记录紧接源提交，工作流复核祖先关系、源码一致性及两个任务，只允许签名记录有差异，使用原包写入 v2 数据，先安装[过渡版 7](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/49032206836) 核对 v3 迁移及修改图标，再原地升级至 8 验证账务及图标颜色保留。下一测试版应相应更新升级基准。

### 每次交付

1. 在新交付前递增开发版本码，保持包名及证书不变。CI 主分支构建完成后，确认同一提交的 build、instrumentation 全部成功，检查 JVM、Lint、Room 迁移和账务报告。普通 Gradle Debug APK 仅供 CI 使用，禁止作为测试版发出。
2. 从对应运行下载 `moneybook-unsigned-inputs`。核对 GitHub 显示的提交号和压缩包摘要。该包只用于构建，含两份未签名应用输入、仪器测试输入及版本元数据。不要安装或分发其中的文件。
3. 在已核验的项目目录用 PowerShell 7.2 或更高版本执行 `./scripts/Sign-TestApks.ps1 -Archive <压缩包> -Sha256 <GitHub给出的ZIP摘要> -Commit <完整提交号> -BuildTools <已核验的Android构建工具35.0.0目录> -Java <已核验的Java17可执行文件>`。脚本从当前用户凭据保护文件读取密码，仅传入签名子进程，分别校验包名、版本、禁用权限、证书和签名者数目。缺少密钥或检查失败立即停止，不复用部分结果。
4. 仅在空白隔离模拟器上装 previous.apk 及 instrumentation.apk。使用指定模拟器序列号运行 `adb -s <序列号> shell am instrument -w -e upgradePhase before -e class com.personal.moneybook.data.UpgradePersistenceTest com.personal.moneybook.test/androidx.test.runner.AndroidJUnitRunner`。确认成功后用 `adb -s <序列号> install -r -t current.apk` 原地升级，将 before 换成 after 再验证。必须分别看到一项通过，核对安装版本确实增加。禁止清除或卸载旧包。严禁在用户手机或已有数据的模拟器运行这些写入测试。
5. 交付前再用 apksigner verify --verbose --print-certs 核对 current.apk 证书，记录文件 SHA-256。只交付这一份。相邻版本来自同一代码提交，验证签名覆盖及 Room 数据保持，旧库结构迁移由独立 MigrationTest 验证。两者都不能证明不同签名的原始第一阶段可以覆盖安装。

## 2026-12-12 原始 APK 复核

从 [第 4 次运行](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48970747868) 取回 Artifact `16615955261`，并复核已下载的 [第 9 次运行](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48979700733) Artifact `16618683270`。两份 APK 均通过 Android Build Tools 35.0.0 的 apksigner 验签。包信息来自 aapt2 读取的 APK 清单。

| 检查项 | 第一阶段 d382d77 | 第二阶段 664806b |
| --- | --- | --- |
| applicationId | com.personal.moneybook | com.personal.moneybook |
| versionCode | 1 | 1 |
| versionName | 0.1.0 | 0.1.0 |
| 签名 | 单签名，APK v2，RSA 2048 | 单签名，APK v2，RSA 2048 |
| 证书 SHA-256 | `cc9f18144735add085cfd7b20b658789ad6a50f95e8b82830c204cfc89c38d4b` | `e6e260a5de883d2d34ae494662d5093266256f75d8bb52ea61ae1c1c0cb275bb` |
| APK 文件 SHA-256 | `cf0a93ae092e38f60c122718ae0125147f678d2b20ba7fb3d41f715ceae37989` | `836db93bb18d10a5ffa1cf412868dcdee303c3cb0bd68237a9e1d4a68df2348c` |

两者证书主题均为 Android Debug，公钥指纹不同，无签名轮换链。同包名的两个原包无法相互覆盖，单调高版本号不能解决证书冲突。尚未直接读取手机安装包或系统安装日志。若手机安装来源存疑，应先核对手机端安装包证书。

复核命令适用于已安装 Android SDK Build Tools 的终端，对两份 APK 分别执行。

```text
aapt2 dump badging <APK路径>
apksigner verify --verbose --print-certs <APK路径>
```

## 密钥来源与数据保护

两个提交均使用托管的 ubuntu-latest，执行默认 Debug 签名。日志均有 validateSigningDebug，未配置固定签名或还原用户目录下的 debug.keystore。两次 Gradle 用户目录缓存均未命中，Artifact 中没有密钥。托管任务使用新的虚拟机，缺少旧密钥时 Android 工具生成新调试密钥。两个实测产物证明密钥不同，不能据此断言已逐个验过所有历史运行。参考 [Android 应用签名](https://developer.android.com/studio/publish/app-signing) 与 [GitHub 托管 Runner](https://docs.github.com/en/actions/concepts/runners/github-hosted-runners)。

1. 保留手机上的第一阶段应用和数据。项目历史和可用构建产物中未发现第 4 次原私钥，APK 内的证书不能还原私钥。若另有备份，在本机确认含私钥条目且证书指纹匹配第 4 次记录后再安排签名。不要把密钥、密码或真实账单发到聊天、仓库或日志。
2. 没有原私钥时无法直接原地升级。第一阶段源码只有导航和数据库定义，未发现实际打开账本数据库的调用，仍需确认手机数据情况。如有重要数据，先保留原安装，另行评估经用户授权的本地备份与可恢复性，未经验证不能承诺能够迁移。可先在另一台设备上全新测试。仅在确认无需保留或已有验证过的备份并明确授权后，才能考虑卸载重装。
3. 保持包名。一个新固定测试签名只能从采用该签名的首次安装开始支持后续同签名升级。今后转用独立正式签名也需要提前安排数据迁移。禁止通过改包名、清空数据库或跳过验收规避问题。

## 用 GitHub KVM 验证本机签名产物

1. 本机签名脚本保留构建输入的 ZIP 对齐，对 API 26 及以上启用 v2 和 v3 签名。请对三份产物分别核验证书。CI 不生成交付签名，不能通过获取公钥或签名块给其他文件签名。
2. 执行 `python scripts/test_signature.py export <本机脚本输出的待验收目录> <源运行数字ID>`。此脚本只读三个 APK 及对应的 CI 输入，生成 `.github/test-signatures.json`。内容仅有公开 APK 签名块、摘要、源提交、版本码和运行 ID，不含私钥、口令或 APK 文件。脚本会先核对还原包与本机签名包逐字节相同。
3. 经安全检查后提交公开签名记录。推送至 main 后，“固定签名覆盖安装”工作流读取原运行的输入文件（保留 7 天），核对提交及两个任务结果，恢复三个已签文件并验证 SHA-256、固定证书和版本。它用全新 API 35 KVM 模拟器执行上述 before、覆盖安装、after 检查。缺少输入或任何检查失败时不上传。不得把带有私钥的文件放入输入目录。
4. 仅从成功的覆盖安装运行获取 `moneybook-fixed-debug-<源运行ID>`，核对解压后的 APK 与本机 current.apk 摘要。一般构建的临时调试签名仅用于隔离 CI 运行。不要将 `.bin` 文件或旧版测试输入当作交付件。每次交付需更新公开签名记录，不能复用旧记录签署新版本。

首次验证记录见 [覆盖安装运行 48986086914](https://github.com/shaluoshaluo0/MoneyBook/actions/runs/48986086914)。使用源运行 48984942468 的 versionCode 2、3，升级前后测试均通过。下载文件的 SHA-256 和验收边界见 [进度](PROGRESS.md)。
