# Thunderbird Translate

基于 [Thunderbird Android](https://github.com/thunderbird/thunderbird-android) 的邮件翻译。这是独立应用，包名 `net.zzr.thunderbird.translate`，Debug 包名是 `net.zzr.thunderbird.translate.debug`。

- 上游基线 commit：`ac6fee2ad83642008491e2db964b3e482baae805`（main）
- 不预置任何 API Key。密钥由用户在应用里填写，保存在本机
- 不使用官方 Thunderbird 的 Google OAuth 客户端身份
- 本说明对应已推送到 GitHub 的源码。安装包见 Releases（最新 v28.1）

## 功能

- 在邮件阅读页可以把邮件翻译成中文。原文保留，不会写回原始邮件。
- 收件人行下方有一键翻译椭圆按钮，点一下直接翻译；翻译中按钮显示「正在翻译…」，点击可取消，不用滑到邮件底部看状态。菜单里的「翻译成中文」仍保留。
- 翻译成功后，译文按段落插在对应原文的下面。译文是橙色字，左侧有一条橙色竖线。图片和原有排版留在原处。成功结果不是在邮件底下另加一整块译文。
- 重新翻译、复制译文、收起/展开、更换引擎仍可用。收起后，插进去的译文消失，原文恢复成翻译前的样子。展开后，译文回到各段下面。
- 失败、取消、等待隐私确认、需要配置时，原因和操作仍显示在邮件下方的面板里，不会插进正文。
- 主引擎由用户在设置里选择 Google Cloud Translation 或百度翻译。
- 备用引擎是用户选择的 OpenAI 兼容 AI。主引擎没有响应时，自动改用这个备用引擎，并在结果上标明回退。
- 每个接口配置都有「测试响应」按钮。
- 第一次把正文发给某个服务商之前，会提示一次隐私说明。

## 截图

真机截图，原图未裁剪。

翻译前（原文）：

<img src="docs/screenshots/before-translation.jpg" alt="翻译前的邮件原文" width="280">

按段落翻译后：

<img src="docs/screenshots/after-translation.jpg" alt="按段落插在原文下面的译文" width="280">

翻译设置页：

<img src="docs/screenshots/settings.jpg" alt="翻译设置页" width="280">

## 构建

本仓库用 `overlay/` 保存相对上游基线的改动和新增文件。先检出上游基线，再把 overlay 套上去，然后构建。

```bash
git clone https://github.com/thunderbird/thunderbird-android.git src
cd src
git checkout ac6fee2ad83642008491e2db964b3e482baae805
rsync -a ../overlay/ ./
./gradlew :app-thunderbird:assembleFossDebug
```

也可以在本仓库根目录执行：

```bash
scripts/apply-overlay.sh /path/to/thunderbird-android
```

Release 包：

```bash
./gradlew :app-thunderbird:assembleFossRelease
```

签名密钥不在本仓库里。没有自己的签名配置时，Release 构建不会带上可用的发布签名。Debug 包使用 Android 调试签名。

需要 JDK 21 和 Android SDK。

## 自动构建（GitHub Actions）

`.github/workflows/build-release.yml`：在 Actions 页手动运行（填版本号和 versionCode），或推送 `v*` 标签（标签须与 `overlay/app-thunderbird/build.gradle.kts` 里写死的 versionName 一致），即自动拉上游基线、套 overlay、编译签名并发布 Release。

签名需要仓库 Secrets（Settings → Secrets and variables → Actions）：`TT_KEYSTORE_BASE64`（keystore 文件的 base64）、`TT_KEYSTORE_PASSWORD`、`TT_KEY_ALIAS`、`TT_KEY_PASSWORD`。密钥不进仓库。

## 许可

沿用上游 Thunderbird Android / K-9 Mail 的许可证，见上游 `LICENSE`（Apache License 2.0）。
