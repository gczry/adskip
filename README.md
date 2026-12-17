# 鲸鲸跳过（AdSkip）

一个 Android 小工具：帮你在其他 App 启动时，自动点掉开屏广告上的「跳过」按钮。

## 功能

- 监听前台 App 切换，在启动后的若干秒内（默认 6 秒，可在 1~10 秒之间调）扫描界面
- 自动识别并点击：`跳过`、`跳过广告`、`跳过3s`、`3s跳过`、`跳过 5 秒`、`Skip`、`Skip Ad` 等按钮，以及 id 里带 `skip` 的可点击节点
- 优先用真实点击事件，点不动时退化为无障碍手势点坐标
- 全程本地判断，没有网络权限，不上传数据
- 主界面有总开关、生效窗口滑块、最近动作日志

## 已知限制

- 对 Flutter、WebView、游戏引擎、自绘广告等拿不到标准控件的界面可能无效；那种要看具体 App 的控件结构单独加规则
- 只在 App 启动后的窗口期内生效，避免误点内容页里的「跳过」
- 小米/华为/OPPO/vivo 等系统可能会杀无障碍服务：需要把本 App 加入最近任务锁定、允许自启动、电池设为不限制
- Android 13+ 部分系统对侧载 APK 的无障碍权限有「受限设置」：先到系统应用信息里允许「受限设置」再开启无障碍
- 部分 App 会把「跳过」做成倒计时结束后才出现，窗口时长默认 6 秒够用，广告长的话可以在 App 里调长

## 怎么装到手机

1. 编译出 APK（见下）
2. 传到手机上安装（允许安装未知来源应用）
3. 打开 App → 点「去开启无障碍服务」→ 系统设置里找到「鲸鲸跳过」→ 打开
4. 回到 App 确认状态显示「已开启」

## 怎么编译成 APK

需要：**Android Studio 2026.2 及以上**（自带 JDK 25）、**Android SDK Platform 34**、**Build-Tools 34.0.0**。工程自带 Gradle Wrapper（Gradle 9.6.0），首次同步时会自动下载 Gradle 和 AGP 9.5.0 的依赖。

### 方式一：Android Studio（省心）

1. 启动 Android Studio，在欢迎页点 **Open**（如果已经打开了别的窗口，用菜单 File → Open）
2. 选中 `AdSkip` 文件夹 → OK
3. 弹出「Trust Project?」点 **Trust Project**
4. 等底部的 Gradle 同步进度条走完（首次会下载 Gradle 9.6.0 和依赖，可能几分钟）
5. 顶部菜单 **Build → Build App Bundle(s) / APK(s) → Build APK(s)**
6. 右下角提示完成后点 **locate**，APK 在 `app/build/outputs/apk/debug/app-debug.apk`

> 如果同步时提示缺 SDK 组件，按提示点安装（或到 Tools → SDK Manager，勾选 Android 14.0 (API 34) 和 Build-Tools 34.0.0）。
> 如果提示 SDK location not found，到 Settings → Languages & Frameworks → Android SDK 里把 SDK 路径设为 `C:\Users\26551\AppData\Local\Android\Sdk`。

### 方式二：命令行

```powershell
# 在 AdSkip 目录下（JDK 17+，Android SDK 已装好）：
.\gradlew.bat assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

配置好 `ANDROID_HOME` 或 `ANDROID_SDK_ROOT` 后，Gradle 会自动找到 SDK。

### 方式三：GitHub Actions 云构建（不想本机装 SDK）

把整个 `AdSkip` 工程推到你的 GitHub 仓库，`.github/workflows/android.yml` 会自动编译，跑完后在 Actions 页面的 Artifacts 里下载 `app-debug.apk`。

## 文件结构

```
AdSkip/
├─ build.gradle.kts
├─ settings.gradle.kts
├─ gradle.properties
├─ gradlew / gradlew.bat / gradle/wrapper/   # 工程自带的 Gradle Wrapper
├─ app/
│  ├─ build.gradle.kts
│  └─ src/main/
│     ├─ AndroidManifest.xml
│     ├─ java/com/dafeiyu/adskip/
│     │  ├─ MainActivity.kt        # 主界面：开关、滑块、日志
│     │  └─ AdSkipService.kt       # 无障碍服务：识别并点击「跳过」
│     └─ res/
│        ├─ drawable/ic_launcher.xml
│        ├─ values/strings.xml
│        └─ xml/accessibility_service_config.xml
└─ .github/workflows/android.yml
```
