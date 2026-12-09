# iOS 构建、安装和使用

## 产物是什么

Mixn iOS 使用原生 SwiftUI / UIKit / WebKit，最低 iOS/iPadOS 15.0；应用 ID 为 `io.github.hyperionhxh.mixn`。当前与 Android 同为 `1.23.2 / 41`，两端使用同一标签联合发布。

交付文件为 `Mixn-iOS-1.23.2-Unsigned.ipa`，另附 SHA-256 与构建来源 JSON。**未签名 IPA 不能直接安装到普通 iPhone，需先签名。** 它不在 App Store / TestFlight 分发，不含 Apple 账号、证书或站点会话，也不需要 JIT。

- GitHub Actions 的 artifact ZIP 是运输容器；先解开外层 ZIP，取得里面的 `.ipa`，不要把外层 ZIP 直接导入安装工具。
- 正式 IPA 来自 iPhoneOS arm64 Release 构建；iOS Simulator `.app` 不能装到手机。
- 模拟器、自动断言、截图和录屏只能证明对应测试场景；不是所有型号/系统/网站账号的保证。每次验收以精确提交、Actions run 和产物摘要为准。

### 1.23.2 下载重试验收

- [USB 验收构建 48315305183](https://github.com/HyperionHXH/lightnovel-android-aggregator/actions/runs/48315305183)，源码 `02e24e6`。独立验收包在 iPhone 6s Plus（iOS 15.8.3）通过 8 项检查：两来源各验证指定章节、恢复进度、跨卷切章和模拟限流后自动续下。未覆盖安装正式 IPA，未验证真实账号下载。
- [联合发布 48319692587](https://github.com/HyperionHXH/lightnovel-android-aggregator/actions/runs/48319692587) 使用标签源码 `e899399`，与 USB 候选的应用源码相同。公开 APK 与 IPA 已重新下载，版本 `1.23.2 / 41`、摘要及 IPA 来源一致；APK 签名与 1.23.1 一致。该发布工作流未运行 iOS 模拟器巡检。

### 1.23.1 阅读体验验收

- [联合发布 48122000468](https://github.com/HyperionHXH/lightnovel-android-aggregator/actions/runs/48122000468)使用标签源码 `0055472`，通过 iOS 原生回归和界面巡检，以及 Android 测试、Lint、签名构建。公开 APK 和 IPA 已回下载，摘要、版本 `1.23.1 / 40` 和 IPA 来源匹配；APK 证书与 1.23.0 相同。
- [iOS 模拟器验收 48116551671](https://github.com/HyperionHXH/lightnovel-android-aggregator/actions/runs/48116551671)：73 项 XCTest、2 项 XCUITest 通过；38 张截图和两份导出文件的摘要匹配，抽查了发现、详情、目录、阅读器、书架和大字布局。
- 同版独立 USB 验收包在 iPhone 6s Plus（iOS 15.8.3）通过 6 项双源阅读检查。未在真机覆盖安装公开的正式 IPA，也未使用真实站点账号。

### 1.23.0 下载功能验收（2026-11-05）

- 下载：[IPA](https://github.com/HyperionHXH/lightnovel-android-aggregator/releases/download/v1.23.0/Mixn-iOS-1.23.0-Unsigned.ipa)、[SHA-256](https://github.com/HyperionHXH/lightnovel-android-aggregator/releases/download/v1.23.0/Mixn-iOS-1.23.0-Unsigned.ipa.sha256)、[构建来源清单](https://github.com/HyperionHXH/lightnovel-android-aggregator/releases/download/v1.23.0/Mixn-iOS-1.23.0-Unsigned.json)。正式文件以该清单和摘要区分，不将候选构建冒充标签产物。
- 功能候选源码 `93f1b8daca25d61848edc58e2194b553f0fffdcb`，[验收 run 42016202557](https://github.com/HyperionHXH/lightnovel-android-aggregator/actions/runs/42016202557)：Xcode 16.4 / iPhone 16 / iOS 18.5，iPhoneOS arm64 Release、73 项 XCTest / 2 项 XCUITest，均 0 failure。
- 38 张原生截图已逐张目视，包含下载章节明细、已下载卷章标记，以及删除后导航保留并恢复可下载。录屏 647.368333 秒 / 4853 可解码帧，摘要及完整性通过，不宣称逐帧观看；实际 EPUB 含 4 章、ZIP/XML 校验通过，TXT 完整末段和 UTF-8 中文通过。
- 修复旧版选卷误判全书完成、购买结果同步、活动下载观察合并、删除后迟到错误和列表删除导致的导航栈退出；保留来源移除/账号重新锁定后的已保存正文与导出入口。
- 正式标签源码 `104676ce22629019f19303dd6e9fc6d7a82445f4` 的[联合发布 run 42021077247](https://github.com/HyperionHXH/lightnovel-android-aggregator/actions/runs/42021077247) 已重新通过 73 项 XCTest / 2 项 XCUITest 与 Android 测试、Lint、签名构建；正式 38 张原生截图已核验摘要并目视。公开入口重新下载的 IPA 为 4,833,883 字节，SHA-256 `c3a1f63d08b0a0faa77af63e698093eea1331f01a45e089e36ced9840a0aa388`，与正式摘要及来源清单一致。APK 为 32,677,717 字节，SHA-256 `f73ccae6f71c1bf7acc538f2ce142b1e02403d95f5c288df47ae52bede35121d`，版本 `1.23.0 / 39`、APK 签名校验通过。
- UI 账号和正文为 DEBUG 隔离夹具。未验证实体 iPhone/iPad 签名安装、真实账号付费/签到写入、所有最低系统和设备组合、真机权限拒绝、后台调度与硬件；不称作全部真机验收通过。已有用户先导出备份、使用原签名方式覆盖升级，不要先卸载。

### 历史：1.22.2 修复版验收（2026-10-28）

- 下载：[阅读器修复版 IPA](https://github.com/HyperionHXH/lightnovel-android-aggregator/releases/download/v1.22.2/Mixn-iOS-1.22.2-Unsigned.ipa?revision=49e9731)、[SHA-256](https://github.com/HyperionHXH/lightnovel-android-aggregator/releases/download/v1.22.2/Mixn-iOS-1.22.2-Unsigned.ipa.sha256?revision=49e9731)、[构建来源清单](https://github.com/HyperionHXH/lightnovel-android-aggregator/releases/download/v1.22.2/Mixn-iOS-1.22.2-Unsigned.json?revision=49e9731)。
- 修复新书不先点“开始阅读”、直接点章节时空白全屏且无法返回；同时修复历史继续阅读误跳详情、社区子页导航、下载取消/重试和退出阅读时的进度同步。WebKit 就绪不依赖动画帧，页面挂载且尺寸有效后才开始加载与排版计时。
- 源码 `49e9731b800b7ba78e447e4ffba67e4ac3f6a34a`，[验收 run 40687351676](https://github.com/HyperionHXH/lightnovel-android-aggregator/actions/runs/40687351676)。本次仅更新既有 `v1.22.2` 的 iOS 附件，Android APK、版本和标签均不变；IPA 源码与早先 Android 标签不同，以来源清单为准。
- Xcode 16.4 / iPhone 16 / iOS 18.5：device Release、66 项 XCTest（0 failure / 0 skip）、2 项生产路径 XCUITest（0 failure / 0 skip）。双源新书直接打开第 2 章、返回后打开第 1 章，以及历史继续阅读退出后返回历史列表均实际执行。真实联网仅覆盖 LK 匿名资源身份一致性及 LNS 匿名握手/认证边界；UI 账号和正文是 DEBUG 隔离夹具，不代表真实账号验收。
- 35 张原生截图已通过五组拼图逐张目视，覆盖首次选章/返回、WOFF2、三种阅读模式、插图、历史及既有完整流程。录屏 `340.073333` 秒 / `4252` 可解码帧，已核验摘要和完整性，不宣称逐帧观看；实际 EPUB 含 4 章且 ZIP/XML 校验通过，TXT 含完整末段和 UTF-8 中文。
- IPA `4,755,852` 字节，SHA-256：`512442f58f7887f3911601b7e7130f033f23e2befb2eef3a56425b318fcfebbe`。应用内版本保持 `1.22.2（38）`，与初版同号；通过摘要和构建来源清单辨认修复版，而不是只看版本号。已有用户使用原签名/安装工具覆盖升级前先备份，不要先卸载。
- 当前三个同名 iOS Release 附件由上述已验收修复包替换；初版源码/验收记录保留在 `AI_HANDOFF.md` 的历史段落。证据位于当前 run 的 `mixn-ios-acceptance` / `mixn-ios-surfaces`；Actions 附件按保留期失效，正式下载以 Release 为准。
- 未验证：实体 iPhone/iPad 签名安装、全部最低系统/横屏/多窗口组合、真实账号注册/付费解锁/签到写入、真机相册权限拒绝、后台调度与硬件行为。不将这些限制称作全部真机验收通过。

## 安装路径

以下官方文档于 2026-10-27 查证。系统及工具政策会变化，请安装前再次核对官方兼容表；不要向本项目、Issue 或陌生签名服务提供 Apple 账号密码。

### AltStore Classic

1. 按 [AltStore 官方安装文档](https://faq.altstore.io/altstore-classic)安装 AltServer 和设备端 AltStore，完成工具要求的电脑连接与账号设置。
2. 设备端 **My Apps → `+`** 选择本项目的 IPA，由工具使用你的签名身份处理并安装。
3. 按系统提示信任开发者、启用开发者模式（若系统要求）。
4. [官方 Getting Started](https://faq.altstore.io/altstore-classic/your-altstore)说明，普通免费账户侧载应用通常 7 天到期、同时活跃应用数量受限；在到期前按工具流程刷新。付费账号及其他渠道以各自政策为准，项目不能保证永久签名。

### SideStore

先阅读 [官方前提](https://docs.sidestore.io/docs/installation/prerequisites)。当前要求 iOS/iPadOS 15+、锁屏密码、Apple Account、首次安装用电脑、Wi-Fi，并在安装/更新/刷新时开启官方要求的设备内 VPN。按官方安装流程完成后，在 SideStore 导入本项目 IPA。不要把任意网络连接或项目模拟器的代理设置当成 SideStore 所需环境。

### 已有 TrollStore / 越狱环境

只有已经符合 [TrollStore 官方支持范围](https://github.com/opa334/TrollStore)的设备才使用它导入 IPA：当前支持 14.0 beta 2–16.6.1、16.7 RC（20H18）、17.0；Mixn 自身仍需 15.0+。不能由此推断 16.7 正式版、17.0.1+ 或任意新 iOS 可安装。越狱与其他安装工具各有设备/系统要求，项目不附带破解、签名绕过或永久安装能力，也不建议仅为 Mixn 修改设备安全环境。

## 升级与数据

- 覆盖升级尽量保持同一 Bundle ID、安装工具和签名团队。更换签名身份可能造成无法覆盖、钥匙串不可访问或重新登录。
- **先在 App 中导出需要保留的书籍到沙盒外，再升级。不要先卸载。** 卸载会删除沙盒；重装不保证找回账号、进度、下载、自选字体或导出。
- Android 与 iOS 没有自动传输整份本地数据库；两个来源的远端书架/历史仍按来源账号和网站能力同步，不能把本地阅读进度误称通用云同步。
- 站点会话存 iOS Keychain，不存密码；退出一个来源不会退出另一个来源。钥匙串可能跨卸载保留，具体由系统/签名身份决定。
- 离线正文和必需字体在 Application Support，临时内容另有所有者和限额；“数据与统计 → 清理临时缓存”不删除下载、导出、自选字体和阅读进度。
- 设置中选择的文件夹是系统授权的**导出目标**。离线正文仍在 App 私有目录；这不是 Android SAF 整个书库迁移的同一存储机制。目录授权失效时重新选择，不会偷偷删除旧文件。

## 平台限制

| 项目 | iOS 行为与边界 |
| --- | --- |
| 音量键翻页 | 不使用私有 API 接管硬件音量键，也不伪装已支持；使用点击区域、滑动和阅读菜单翻页。系统音量照常工作。 |
| 后台下载 | 前台完成、保存章节检查点；系统挂起可能中断。返回前台/重启后恢复排队和中断任务，手动取消/删除不自动复活。 |
| 更新提醒 | 使用 BGAppRefreshTask 和本地通知，需授权及系统实际调度；“最早六小时后”不是每六小时必定执行。强制退出、低电量和系统策略可能阻止。 |
| 应用更新 | 只能打开发布页取得新 IPA，再用原安装工具处理；不执行 Android APK 安装器，不保证静默升级。 |
| 屏幕方向 | iOS 16+ 请求系统几何方向；iOS 15 限制可用方向并由实际设备旋转生效。多窗口/分屏仍受系统约束。 |
| 正文字体 | 轻书架要求的专用字体必须成功取得才显示正文；不以系统字体展示混淆文字。自选字体仅作用于不强制专用字体的章节。 |
| 网络 | 使用系统 HTTPS 与来源协议，不关闭证书验证、不打包用户电脑代理。局域网、防火墙、VPN、站点限制仍可能影响真实连接。 |
| 照片与文件 | 只在用户操作时请求相册写入/文件夹授权。模拟器不代替真实照片权限、设备音量、亮度、锁屏或存储提供商验收。 |

## 在 Mac 上构建

固定工具链见 [`ios/toolchain.json`](../ios/toolchain.json)：Xcode 16.4，iOS 18.5 模拟器作为验收基线；目标最低系统仍为 15.0。XcodeGen 工程由 [`ios/project.yml`](../ios/project.yml)生成，生成工程不入 Git。

```bash
python3 scripts/ios/check_contract.py
xcodegen generate --spec ios/project.yml
xcodebuild -project ios/Mixn.xcodeproj -scheme Mixn -configuration Release \
  -sdk iphoneos -destination 'generic/platform=iOS' \
  -derivedDataPath build/ios/device CODE_SIGNING_ALLOWED=NO build
python3 scripts/ios/package_ipa.py \
  --app build/ios/device/Build/Products/Release-iphoneos/Mixn.app \
  --output build/ios/ipa/Mixn-iOS-1.23.2-Unsigned.ipa
```

Windows 可运行 Android 和 USB 真机验收；iOS 原生编译与模拟器 XCTest/XCUITest 仍在 macOS 上执行。

Xcode 16.4 的 iOS 18.5 模拟器有 [WebKit 官方缺陷 293831](https://bugs.webkit.org/show_bug.cgi?id=293831)：最低部署低于 18.4 且调用 Swift WebKit overlay 的应用可能在启动时找不到 `libswiftWebKit.dylib`。CI 使用官方第二种 workaround，从实际 simulator runtime 找到 `System/Cryptexes/OS/usr/lib/swift`，仅在生成的 `.xctestrun` / UI 启动环境中设置 `DYLD_FALLBACK_LIBRARY_PATH`；不提高部署目标，不把模拟器库或此环境写入 Release IPA。

## Windows 开发：GitHub 编译 + USB 真机

日常改动在现有开发分支运行 `ios.yml` 的 `usb` 模式。GitHub 只编译 arm64 正式版和独立的 `Mixn 验收` 候选包，不启动模拟器、不申请发布权限；正式包不含夹具，两者不可互换。

```powershell
gh workflow run ios.yml --ref <开发分支> -f mode=usb
gh run download <RUN_ID> -n mixn-ios-usb-acceptance -D <空的产物目录>
python scripts/ios/run_usb_acceptance.py <产物目录> --source <完整提交SHA> --output <新证据目录> --install
```

用安装了 `pymobiledevice3` 的 Python 和已配对、解锁的 USB iPhone 运行。下载验收需要手机有可用网络接口，但使用隔离数据，不请求真实站点。Windows 工位复用 D 盘现有 USB 工具，不需要虚拟机。验收包的 ad-hoc 签名仅适用于已有兼容安装环境的测试机；普通设备先用原签名工具安装，再不带 `--install` 运行。脚本只操作独立验收 App，不卸载应用，也不操作正式 Mixn。证据包含源码提交、候选 IPA 摘要、系统版本、检查结果和实屏截图。

首轮 USB 验收：[构建 48118523041](https://github.com/HyperionHXH/lightnovel-android-aggregator/actions/runs/48118523041)，源码 `0055472`。iPhone 6s Plus（iOS 15.8.3）通过 6 项阅读检查：轻之国度、轻书架各直接打开第 2 章、恢复段落位置、跨卷切到第 3 章。已核对验收包与实屏截图的 SHA-256；未覆盖安装正式 Mixn。

## 联合发布与可选云端巡检

发布前完成 Android 定向检查，以及待发源码的 USB 真机验收。验收通过才推版本标签；[`release.yml`](../.github/workflows/release.yml) 在 GitHub 从同一标签构建生产签名 APK 和无签名 arm64 IPA，运行 Android 测试和 Lint，不启动 iOS 模拟器。验收包不进入 Release。

需要补充覆盖时，可手动运行 [`ios.yml`](../.github/workflows/ios.yml) 的 `full` 模式，执行 XCTest、界面巡检和截图/录屏核验，不是发布前置条件。该模式另有匿名联网检查，不等于真实账号下载或付费操作验收。

正式产物核对版本、SHA-256 和标签提交；发布后从公开入口重新下载校验。普通功能和修复在同一开发线维护。平台独有同版本修复须获授权，只更新对应附件，不移动历史标签。见[双端功能对照](PLATFORM_PARITY.md)。

## 免责声明

Mixn 是独立、非官方客户端，与 Apple、轻之国度、轻书架、AltStore、SideStore 或 TrollStore 均无隶属、合作或担保关系。第三方名称和商标属于其权利人；MIT 许可证只覆盖本项目有权许可的客户端源代码，不授予小说、封面、插图、字体或站点数据的额外权利。

使用前应遵守适用规则、来源服务条款、账号权限和内容授权。软件不托管小说、不提供破解付费章节、规避认证或批量分发服务；下载/导出只用于有权访问的内容，请勿公开传播或用于侵权用途。账号权限、站点数据、接口变化、断网、系统调度、签名过期/吊销、第三方工具或用户操作均可能导致功能中断、无法启动或数据丢失；请自行保留重要导出并保护账号。

软件按 [MIT License](../LICENSE)所述“现状”提供，不承诺不中断、无错误、永久签名或适用于所有设备。以上说明不排除适用规则中不可排除的权利，也不是对第三方安装工具的安全背书。
