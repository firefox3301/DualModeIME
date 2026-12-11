# 双模输入法 · DualMode IME

[简体中文](README.md) | [English](README.en.md)

一个 Android 自定义输入法实验项目：**在同一个输入法窗口内**，于「拼音 / 英文键盘」和「WebView 网页浏览器」之间切换。浏览器不是独立 Activity，也不是悬浮窗，而是直接替换输入法自身的输入视图。

> **项目状态**：`1.0.0`，实验性项目。已在 Android Emulator Pixel 5 / Android 14（API 34）上完成基础验收，尚未覆盖所有厂商 ROM。
>
> **合规使用**：本项目仅用于 Android 输入法、`InputMethodService` 与 WebView 集成的研究和学习。**禁止**用于考试作弊、绕过监考或分屏检测、规避学术诚信规则，以及任何违法用途。作者不对滥用行为负责。

## 功能

### 普通键盘

- 中文全拼输入：整词优先、前缀预测、单字候选、双音节组合兜底。
- 离线词库：约 400 个拼音音节、7,000 余条词语候选；不联网、不上传输入内容。
- 英文 QWERTY；Shift 单击一次性大写；中/英状态本地保存。
- 数字/符号页、删除、空格、回车。
- 中文模式自动转换常用中文标点。
- 通过 `InputConnection` 向当前应用提交文字，不依赖剪贴板或无障碍服务。

### 网页模式

- 点击「网页」后，字母键盘整体隐藏，输入法窗口扩展为 WebView 浏览器。
- 后退、前进、刷新。
- 地址栏使用**输入法内置小键盘**，不依赖系统软键盘。
- 支持完整 URL、裸域名自动补全、`localhost` / IP / 端口、搜索关键词。
- JavaScript、DOM Storage、Cookie、缩放、滚动、链接点击。
- 内置离线主页与测试页，无网络也能验证加载、滚动、链接和 JS。
- 键盘与浏览器切换只改变 View 可见性：WebView 不销毁，URL、历史和滚动位置保留。
- 返回键顺序：关闭地址层 → 网页后退 → 返回键盘。
- 输入法窗口高度随模式变化；为系统导航栏预留安全区；横屏已适配。

## 截图

| 设置页 | 普通键盘 | 拼音候选 |
|---|---|---|
| ![设置页](docs/screenshots/01-setup.png) | ![键盘](docs/screenshots/02-keyboard.png) | ![拼音候选](docs/screenshots/03-pinyin-candidates.png) |

| 网页模式（输入法窗口内） | 地址栏 / 内置小键盘 | 网页交互 |
|---|---|---|
| ![网页模式](docs/screenshots/05-browser-home.png) | ![地址栏](docs/screenshots/06-address-editor.png) | ![网页交互](docs/screenshots/08-web-navigation.png) |

| 横屏键盘 | 横屏浏览器 |
|---|---|
| ![横屏键盘](docs/screenshots/09-landscape-keyboard.png) | ![横屏浏览器](docs/screenshots/10-landscape-browser.png) |

## 技术栈

- Kotlin
- Android SDK 34 / minSdk 26
- `InputMethodService` + 自定义 `ViewGroup`
- Android `WebView`
- Gradle 8.0 + Android Gradle Plugin 8.1.0

## 构建

### 环境

- JDK 17（JDK 18 也已验证）
- Android SDK Platform 34
- Android Build-Tools 34.0.0
- 项目自带 Gradle Wrapper 8.0

### Debug APK

```bash
git clone <your-repository-url> DualModeIME
cd DualModeIME
./gradlew :app:assembleDebug
```

产物：

```text
app/build/outputs/apk/debug/app-debug.apk
```

### Release APK

仓库**不包含**签名密钥。需要签名时：

```bash
cp keystore.properties.example keystore.properties
# 编辑 keystore.properties，填入自己的 keystore 信息
./gradlew :app:assembleRelease
```

未创建 `keystore.properties` 时，release 任务仍可构建，但产物是：

```text
app/build/outputs/apk/release/app-release-unsigned.apk
```

`keystore.properties`、`*.jks`、`*.keystore` 已加入 `.gitignore`，不要提交到公开仓库。

## 安装与启用

### 安装

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

也可以把 APK 传到手机后手动安装。仓库只包含源码，不提交构建产物；如需分发，建议使用 GitHub Releases。

首次安装后建议等待 1–2 秒，让系统扫描输入法服务。

### 启用

1. 打开「双模输入法」应用。
2. 点击 **1. 启用输入法**，进入系统「屏幕键盘 / 输入法」设置。
3. 打开「双模输入法（键盘 + 网页）」开关。
4. 返回应用，点击 **2. 选择输入法**，在系统键盘选择器中选择「双模输入法」。
5. 点击 **3. 聚焦测试输入框**，开始验收。

不同厂商路径可能是：设置 → 系统 → 语言和输入法 → 屏幕键盘 → 管理键盘。

### adb 快速启用

```bash
adb shell ime enable com.example.imebrowser/.ImeBrowserService
adb shell ime set com.example.imebrowser/.ImeBrowserService
adb shell ime list -s
adb shell settings get secure default_input_method
```

> 重新安装 APK 后，部分系统会把默认输入法恢复为 Gboard；重新执行 `ime set` 即可。

## 使用

### 拼音 / 英文

1. 在任意输入框点一下，调出双模输入法。
2. 顶部显示「中」时输入 `nihao`，候选栏出现「1 你好」，点击候选或按空格提交。
3. 点击「中/EN」或左上角徽标切换英文。
4. 点击「符」切换数字/符号页，点击「ABC」返回字母页。
5. 回车键优先触发编辑器 `IME_ACTION`，否则插入换行。

### 网页

1. 点击键盘右上角「网页」。
2. 输入法窗口扩展为浏览器；目标应用仍在原应用中，输入法不关闭。
3. 点击主页磁贴，或点击顶部地址栏输入网址/搜索词。
4. 点击「⌨ 键盘」回到拼音键盘；再次点击「网页」会回到刚才的页面和滚动位置。
5. 系统返回键按「地址层 → 网页后退 → 键盘」处理。

## 架构

```text
InputMethodService
└── ImeRootView                 // 单一输入法根布局
    ├── KeyboardPane            // 键盘、候选栏、符号页
    └── BrowserPane             // WebView、地址栏、地址小键盘
```

- `ImeBrowserService` 负责 `InputConnection`、拼音 composing 状态、窗口高度和模式切换。
- `ImeRootView` 同时持有两个 Pane；模式切换只设置 `visibility`，不重建输入视图。
- `BrowserPane` 持有唯一的 WebView；切回键盘时调用 `onPause()`，再进入网页时 `onResume()`，页面状态保留。
- `PinyinEngine` 从 assets 读取生成的 TSV 候选表，完全本地计算。
- `UrlTools` 负责地址归一化与搜索 URL。
- `MainActivity` 提供启用引导和测试输入框。

窗口高度：

- `onEvaluateFullscreenMode()` 返回 `false`，避免系统进入全屏提取模式。
- 键盘模式约占屏幕 35%，浏览器模式约 69%；横屏分别约 56% / 86%。
- `onMeasure()` + `Window.setLayout()` 双保险设置高度。
- 根布局为导航栏预留至少 48dp，避免最底排按键被遮挡。
- `onComputeInsets()` 同步 `contentTopInsets`，目标应用会 resize。

## 项目结构

```text
DualModeIME/
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── assets/                  # 主页、离线测试页、拼音候选表
│   ├── java/com/example/imebrowser/
│   │   ├── ImeBrowserService.kt
│   │   ├── ImeRootView.kt
│   │   ├── KeyboardPane.kt
│   │   ├── BrowserPane.kt
│   │   ├── PinyinEngine.kt
│   │   ├── UrlTools.kt
│   │   ├── MainActivity.kt
│   │   └── Ui.kt
│   └── res/                     # IME 声明、主题、字符串、图标
├── docs/screenshots/
├── tools/generate_pinyin_dict.py
├── TESTING.md
├── NOTICE.md
├── CONTRIBUTING.md
└── README.md / README.en.md
```

## 测试

已在 Pixel 5 模拟器 / Android 14（API 34）/ 1080×2340 / 440 dpi 上手测：

- 拼音 `nihao` → 你好，候选点击与空格提交；
- 英文 `hello`；
- 数字、符号、删除、空格、回车；
- 「网页」切换为输入法内 WebView；
- 地址栏输入 `example.com` 并加载；
- 滚动、链接点击、IANA 页面跳转、WebView 后退；
- 切回键盘再进入浏览器，URL、历史、滚动位置保留；
- 系统返回键三级处理；
- 横屏键盘与横屏浏览器；
- 离线测试页 JS 计数器。

详细记录见 [TESTING.md](TESTING.md)。

## 已知限制

1. **网页表单不能直接调用系统软键盘**。Android IME 窗口是 `FLAG_NOT_FOCUSABLE`，不能同时作为输入目标；网页内输入框只能获得 WebView 内部焦点，不能接收系统 IME 文字。地址栏输入由内置小键盘支持；这是 IME 内嵌 WebView 的平台约束。
2. 拼音词库为离线小型词库，不含云联想、长句纠错、用户词频学习。
3. 浏览器不提供下载、文件选择、弹窗、多标签、无痕模式；这些能力被主动拦截。
4. 只允许 `http(s)`；`intent://`、`mailto:` 等 scheme 会被拦截。
5. 地址小键盘为 ASCII；中文搜索词建议先在其他输入框输入后复制，或使用英文关键词。
6. 为支持普通 http 页面，应用启用了 cleartext traffic；公开部署时请按需收紧。
7. 未覆盖所有厂商 ROM 的输入法窗口高度策略，真实设备可能需要微调。

## 隐私与安全

- 仅申请 `INTERNET` 权限。
- 不申请存储、通讯录、定位、相机、麦克风、无障碍权限。
- 不包含统计 SDK、广告 SDK、云输入 SDK。
- 拼音候选完全本地计算；输入内容只通过 `InputConnection` 交给当前应用。
- WebView 禁止本地文件访问、混合内容、SSL 错误放行；外部 scheme 拦截。
- 下载、弹窗、摄像头/麦克风权限请求被拒绝。
- `allowBackup=false`。
- 网页浏览会产生正常网络请求；Cookie 由系统 WebView 管理，可在系统应用信息中清除应用数据。

## 合规使用

本项目用于技术研究、输入法开发和 WebView 集成学习。请勿：

- 在考试、测评、认证或受监考的活动中使用本项目搜索答案；
- 绕过监考、分屏检测、应用检测或其他考试安全机制；
- 违反学校、机构、平台或当地法律法规的规定。

“不是 Android 分屏”不等于“不会被监考系统发现”。请遵守考试规则。

## 许可证与第三方

- 本项目代码：[MIT](LICENSE)。
- 词表生成使用 [jieba](https://github.com/fxsjy/jieba)（MIT）和 [pypinyin](https://github.com/mozillazg/python-pinyin)（MIT）。
- 详见 [NOTICE.md](NOTICE.md)。
