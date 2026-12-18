# SOURCE_AUDIT.md

- 时间：2026-12-18 Asia/Shanghai
- 上游：https://github.com/thunderbird/thunderbird-android
- 基线分支：main
- 基线 commit：ac6fee2ad83642008491e2db964b3e482baae805
- 说明：chore(deps): bump kotlinBom from 2.4.21 to 2.5.0 (#12149)

## 环境
- JDK 21 (OpenJDK 21.0.13.1)
- Android SDK：platform 34/35，build-tools 34/35，cmdline-tools
- ANDROID_HOME=/workspace/android-sdk
- Gradle wrapper 9.7.0

## 关键模块定位（有源码依据）
- 应用模块：`app-thunderbird`，原 applicationId=`net.thunderbird.android`
- 邮件阅读：`legacy/ui/legacy/.../messageview/MessageViewFragment.kt`
- 正文容器：`MessageContainerView.kt` / `message_container.xml`（MessageWebView）
- 正文数据：`legacy/core/.../MessageViewInfo.java` 字段 `text` / `textPlainFormatted`
- 菜单：`res/menu/message_view_option_menu.xml`
- 设置列表：`SettingsListFragment.kt`
- DI：`LegacyUiDiModule.kt` + 各 `*UiDiModule.kt`，Koin
- OAuth：`app-thunderbird/src/*/kotlin/.../TbOAuthConfigurationFactory.kt`（改包名后不得冒用官方 client）

## 基线构建
- 命令：`./gradlew :app-thunderbird:assembleDebug`
- 结果：BUILD SUCCESSFUL（约 5m35s）
- 产物：fossDebug / fullDebug APK 已生成并复制到 `/workspace/thunderbird-translate/apk/baseline-*.apk`

## 计划包名
- `net.zzr.thunderbird.translate`

## 备注
- 任务指令覆盖 PRD「T0 后暂停」：不等人审，继续实现翻译功能到 APK 发布。
