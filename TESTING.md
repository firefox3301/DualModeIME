# 测试记录（DualMode IME 1.0.0）

测试设备/环境：

- Android Emulator **Pixel 5**
- Android **14 / API 34**
- 分辨率 1080×2340，密度 440 dpi
- 构建：`assembleDebug` 与本地 `assembleRelease`（使用测试机本地签名）
- 测试日期：2026-12-01

## 1. 安装与启用

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
# 首次安装建议等待 1-2 秒，让 PackageManager 扫描 IME service
adb shell ime enable com.example.imebrowser/.ImeBrowserService
adb shell ime set com.example.imebrowser/.ImeBrowserService
adb shell ime list -s
```

实际输出（节选）：

```text
com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME
com.google.android.tts/.../VoiceInputMethodService
com.example.imebrowser/.ImeBrowserService
```

```bash
adb shell settings get secure default_input_method
# com.example.imebrowser/.ImeBrowserService
```

设置页显示「已启用 / 已选中」，见 `docs/screenshots/01-setup.png`。

> 重新安装 APK 后，系统可能把默认输入法恢复为 Gboard；重新执行 `ime set` 即可。

## 2. 普通键盘

### 2.1 中文拼音

操作：

1. 打开应用，点击测试输入框。
2. 确认输入法左上角徽标为「中」。
3. 依次点击 `n i h a o`。

期望/实际：

- 输入框显示带下划线的 composing 文本 `nihao`。
- 候选栏显示 `1 你好`、`2 你号`、`3 你颢`。
- 点击第一候选后，输入框上屏 `你好`，候选栏恢复提示。
- 证据：`03-pinyin-candidates.png`、`04-committed.png`。

### 2.2 英文输入

操作：点击左下角「中/EN」切换到 EN，输入 `hello`。

实际：输入框直接显示 `hello`，无 composing 下划线。Shift 单击后字母大写，输入一个字符后自动复位。

### 2.3 数字、符号、删除、空格、回车

操作：

1. 点击「符」进入符号页。
2. 点击 `1`、`@`。
3. 点击「ABC」回到字母页，输入 `test`。
4. 点击空格，再点击回车。

实际：输入框内容为 `1@test`，光标换到下一行（多行 EditText）。

证据：手动测试截图记录于测试过程；符号页布局见 `README.md` 功能说明。

### 2.4 删除

- 连续点击 `⌫` 可删除候选拼音字符；候选拼音清空后再删除正文。
- 已验证空输入框/正文删除，不崩溃。

## 3. 网页模式

### 3.1 模式切换

操作：点击键盘右上角「网页」。

实际：

- 字母键盘整体隐藏。
- 输入法窗口向上扩展（约屏幕 69%）。
- 顶部出现浏览器工具栏。
- 目标应用仍在原应用内，输入法窗口不关闭，`mInputShown=true`。
- 证据：`05-browser-home.png`。

```bash
adb shell dumpsys input_method | grep -E "mCurMethodId|mInputShown"
# mCurMethodId=com.example.imebrowser/.ImeBrowserService
# mInputShown=true
```

### 3.2 主页与内置测试页

- 主页 4 个磁贴：百度、Bing、Example、本地测试页。
- 点击「本地测试页」后加载 `assets/test.html`，地址栏显示「内置测试页」。
- 点击「点我 +1」：计数从 `0` 变为 `1`，按钮文案变为「很好，再点一次」。
- 证据：`07-offline-js-test.png`。

### 3.3 地址栏输入与网页加载

操作：

1. 点击顶部地址栏。
2. 点击「清空」。
3. 使用内置小键盘输入 `example.com`。
4. 点击「前往」。

实际：

- 地址层关闭，页面加载 `https://example.com/`，地址栏显示 `example.com/`。
- 内容完整显示在输入法窗口内。
- 未打开新 Activity，未跳出输入法。

### 3.4 滚动、链接、后退

- 在 example.com 页面手势上滑：页面滚动到多语言说明区域。
- 点击 `Learn more`：同一 WebView 内跳转到 `www.iana.org/...`，地址栏更新。
- 点击工具栏左箭头：返回 example.com，滚动位置保留。
- 证据：`08-web-navigation.png`。

### 3.5 返回键盘并保留网页状态

操作：

1. 在 example.com 页面滚动到中间位置。
2. 点击「⌨ 键盘」。
3. 再点击「网页」。

实际：

- 键盘模式高度恢复，输入框文字 `你好hello` 保留。
- 再进入网页模式，URL 仍为 `example.com`，滚动位置与之前一致。
- 未重新加载页面，未丢失历史。

### 3.6 系统返回键

按 Android 返回键，按以下顺序消费：

1. 地址输入层打开 → 关闭地址层，浏览器保留。
2. 网页可后退 → 执行 WebView 后退（从 example.com 回到百度等历史页）。
3. 无历史 → 切回普通键盘，输入法仍显示。
4. 再按返回 → 交给系统隐藏输入法。

实际验证通过；`mInputShown=true` 在模式切换后保持不变。

## 4. 横屏

```bash
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
```

- 横屏键盘：4 排按键完整可见，底部导航区预留正确，见 `09-landscape-keyboard.png`。
- 横屏浏览器：窗口占 86%，工具栏、页面、地址栏正常，见 `10-landscape-browser.png`。
- 旋转后输入法会重新显示，WebView 状态保留。

恢复竖屏：

```bash
adb shell settings put system user_rotation 0
```

## 5. 包与构建校验

源码仓库不包含签名密钥。使用本地 `keystore.properties` 构建时，产物为：

```text
app/build/outputs/apk/release/app-release.apk
```

未配置签名时，`assembleRelease` 产物为：

```text
app/build/outputs/apk/release/app-release-unsigned.apk
```

`aapt2 dump badging`（节选）：

```text
package: name='com.example.imebrowser' versionCode='1' versionName='1.0.0'
sdkVersion:'26'
targetSdkVersion:'34'
uses-permission: name='android.permission.INTERNET'
application-label:'双模输入法'
```

## 6. 稳定性观察

- 冷启动输入法时，首次 `WebView` 初始化约需 1–3 秒；初始化期间系统可能延迟显示键盘。等待后重新点击输入框即可。
- 切换模式不崩溃，进程保持同一 PID。
- 页面加载失败时显示内置错误面板，可点击「重新加载」。
- SSL 错误被阻止，不提供“继续访问”。
- 非网页 scheme 会显示「已拦截非网页链接」。
- 下载、权限请求、弹窗被主动拒绝/拦截。

## 7. 未覆盖/平台限制

- **网页表单文字输入**：IME 窗口不是焦点窗口，网页输入框无法调用系统软键盘。地址栏由内置小键盘支持；这是 Android 平台约束，README 第 9 节有说明。
- 未测试所有第三方 ROM 的输入法窗口高度策略；代码使用 `onMeasure` + `Window.setLayout` + 导航栏安全区，但厂商定制仍可能有差异。
- 未测试真实设备上的手势导航高度；模拟器上以 48dp 保底。
- 未测试超大字体/无障碍模式下的键盘布局；当前 UI 以固定 dp + 权重布局。
