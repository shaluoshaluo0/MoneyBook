# 美术资源授权与来源

本文件记录可核实的来源和授权状态。仓库根目录的 Apache 2.0 适用于项目有权许可的程序源码。下列视觉素材均单独管理。项目未对权属不明的作品作原创声明，也未授予其复制、修改、商用、再分发或品牌使用权。已有第三方授权的素材按原条款使用。

## 已确认的第三方图标

`app/src/main/res/drawable/tabler_*.xml` 共 100 个，取自 Tabler Icons 3.34.1 Outline。图标经格式转换及尺寸、线条适配。[来源及转换记录](docs/ICONS.md)和[版权与 MIT 许可原文](app/src/main/assets/Tabler-LICENSE.txt)应随副本保留。

## 待核实的作品

下表中主资源路径相对于 `app/src/main/res/drawable-nodpi/`。提交号仅证明进入本仓库的历史。现有记录不足以证明原作者、素材取得渠道或对外分发权限。

| 文件或资源 | 用途和可追溯来源 | 尚缺的证明 |
|---|---|---|
| `dragon_portrait.webp` | 早期龙娘立绘，首次见于 f5fa61b，仍在源码树中 | 原始出处、作者和使用条款 |
| `silver_ledger.webp` | 明细插画及头像裁切来源，e5f8bce | 原图授权以及裁切、改编与再分发权限 |
| `silver_statistics.webp` | 统计页插画，e5f8bce | 原图来源、授权范围 |
| `silver_profile.webp` | 个人页背景，e5f8bce | 背景及合成内容的来源、授权范围 |
| `silver_horn.png`、`silver_wing.png` | 龙角、银翼装饰，e5f8bce | 图形来源和复用权限 |
| `silver_pearl.png`、`silver_scale.png` | 珍珠、鳞片边角装饰，e5f8bce | 图形来源和复用权限 |
| `silver_moon.png`、`silver_jewel.png`、`silver_signet.png` | 计算器、统计和个人页装饰，e5f8bce | 图形来源和复用权限 |
| `app/src/release/res/drawable-nodpi/ic_silver_launcher_foreground.png` | 用户提供并选定的第二版紫晶银鳞，ab4787c | 已确认用作应用图标，仍需核实权利来源、公开托管、APK 分发和第三方再使用边界 |
| `app/src/release/res/drawable/scale_mask.xml`、`scale_back.xml` 和 `mipmap*/silver*.xml` | 同次提交的单色轮廓、背景及图标适配 | 区分技术布局与图形表达，核对原图改编授权 |

历史中另有 `dragon_chibi.webp`、`dragon_full.webp`、`dragon_header.webp` 和 `mine_sky.webp`，分别可追溯到 f5fa61b 或 a40a66a。当前源码树已不含这些文件，历史仍可访问，权利来源未核实。

## 分发前处理

请逐项保存来源、适用协议及版本、授权人有权授权的依据，并分别核实公开仓库托管、修改、随 APK 分发、下游复用和署名条件。项目接受使用某张图片，不自动证明项目可以向第三方再授权。截图和录屏包含相关图形时也要核对展示权限。未取得足够依据前，不将相关作品标为可自由使用，不将含未清权作品的安装包认定为可发布。若需替换、撤下或处理历史，另行取得确认。

第三阶段将正式前景从同名 silver_scale.png 更名，原始图片字节不变。主资源装饰仍为 silver_scale.png。需在新正式构建验证实际显示。本次调整不改变任何授权范围。
