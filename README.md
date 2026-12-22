# Daily Traffic Status 1.0

一个用于 Android 的今日网络流量显示原型，使用 Kotlin 原生开发。

## 当前版本功能
- 使用 Android `NetworkStatsManager` 查询今日移动网络和 Wi-Fi 的累计接收/发送字节数。
- 每 60 秒刷新一次。
- 通过悬浮窗在屏幕顶部、状态栏下方显示 `今日 1.28GB` 样式的文字。
- 前台服务维持显示，并在通知中同步显示统计值。

## 重要限制
1. 普通第三方应用不能直接把自定义文字插入 Android 系统状态栏时钟旁边。本项目使用悬浮窗，默认放在状态栏下方；不同厂商系统的实际位置可能不同。
2. Android 网络统计需要用户手动授予“使用情况访问权限”。部分设备/系统版本可能对设备级统计返回值有限制。
3. 小米/Redmi 可能需要在系统设置中允许悬浮窗，并将应用后台省电策略设为“无限制”。
4. 当前原型每分钟刷新，不保证系统流量统计即时更新；每日统计按手机本地时间零点起算。
5. 目前没有实现开机广播自动启动，避免在不同 Android 版本上未经验证地声明可用。服务被系统终止后可从应用重新启动。

## 用 Android Studio 构建
1. 安装 Android Studio（建议较新的稳定版）及 Android SDK Platform 35。
2. 选择 **Open**，打开本目录 `DailyTrafficStatus`。
3. 等待 Gradle Sync 完成。
4. 连接 Android 手机并开启 USB 调试，或选择 Build > Build Bundle(s) / APK(s) > Build APK(s)。
5. APK 通常生成在 `app/build/outputs/apk/debug/app-debug.apk`。

## 手机上首次使用
1. 打开应用，点“授予使用情况访问权限”，在系统列表中找到 Daily Traffic Status 并允许。
2. 点“授予悬浮窗权限”，允许显示在其他应用上层。
3. 返回应用，点“启动顶部流量显示”。
4. 如果小米系统停止服务，请在应用信息中允许自启动（若有）并将省电策略设为“无限制”。

## 技术信息
- Application ID: `com.example.dailytrafficstatus`
- minSdk: 23
- compileSdk: 35
- targetSdk: 28（原型阶段采用较低目标版本以兼容旧设备的前台服务行为；正式发布前应升级并适配新版本 Android 的前台服务和通知权限要求）

## 不安装 Android Studio：使用 GitHub Actions 云端编译

1. 在 GitHub 新建一个空仓库，例如 `DailyTrafficStatus`（不要勾选自动创建 README）。
2. 解压项目 ZIP，把 `DailyTrafficStatus` 文件夹里的**所有内容**上传到仓库根目录。注意 `.github` 是隐藏目录，也必须上传。
3. 打开仓库的 **Actions** 页面。如果 GitHub 提示启用 Actions，选择启用。
4. 选择左侧 **Build Android APK** 工作流，点击 **Run workflow**，再点击绿色的 **Run workflow**。
5. 等待工作流完成，打开成功的运行记录，在页面底部 **Artifacts** 下载 `DailyTrafficStatus-debug-apk`。
6. 解压下载的 artifact，得到 `app-debug.apk`，传到手机安装。

也可以在仓库推送到 `main` 或 `master` 分支时自动触发编译。

注意：这是 debug 测试 APK，不是 Play 商店发布签名包。首次安装可能需要允许浏览器/文件管理器安装未知应用。
