# DualMode IME

[简体中文](README.md) | [English](README.en.md)

An experimental Android input method that switches **inside its own IME window** between a pinyin/English keyboard and a WebView browser. The browser is not a separate Activity and not an overlay: it replaces the input method's own input view.

> **Status**: `1.0.0`, experimental. Basic acceptance testing was done on an Android Emulator Pixel 5 running Android 14 (API 34). Not yet validated on every OEM ROM.
>
> **Responsible use**: This project is for research and learning about Android `InputMethodService` and WebView integration. **Do not** use it for exam cheating, bypassing proctoring/split-screen detection, violating academic-integrity rules, or any illegal purpose. The authors are not responsible for misuse.

## Features

### Keyboard

- Chinese full-pinyin input with word-first candidates, prefix prediction, single-character fallback, and two-syllable composition.
- Offline dictionary: about 400 pinyin syllables and 7,000+ word candidates. No network, no upload of typing content.
- English QWERTY with one-shot Shift; Chinese/English mode is persisted locally.
- Digits/symbols page, backspace, space, Enter.
- Automatic Chinese punctuation in Chinese mode.
- Commits text through `InputConnection`; no clipboard or accessibility service required.

### Browser mode

- Tapping **网页** hides the letter keyboard and expands the IME window into a WebView browser.
- Back, forward, reload.
- Address bar uses an **in-IME mini keyboard**, not the system soft keyboard.
- Full URLs, bare-domain completion, `localhost` / IP / port, and search queries.
- JavaScript, DOM Storage, cookies, zoom, scrolling, link clicks.
- Built-in offline home and test pages for load/scroll/link/JS checks without network.
- Switching modes only changes View visibility; the WebView is never recreated. URL, history, and scroll position are preserved.
- Back-key order: close address editor → WebView back → return to keyboard.
- Mode-specific IME window height, navigation-bar safe area, and landscape support.

## Screenshots

| Setup | Keyboard | Pinyin candidates |
|---|---|---|
| ![Setup](docs/screenshots/01-setup.png) | ![Keyboard](docs/screenshots/02-keyboard.png) | ![Pinyin](docs/screenshots/03-pinyin-candidates.png) |

| Browser in the IME window | Address editor | Web interaction |
|---|---|---|
| ![Browser](docs/screenshots/05-browser-home.png) | ![Address](docs/screenshots/06-address-editor.png) | ![Web](docs/screenshots/08-web-navigation.png) |

| Landscape keyboard | Landscape browser |
|---|---|
| ![Landscape keyboard](docs/screenshots/09-landscape-keyboard.png) | ![Landscape browser](docs/screenshots/10-landscape-browser.png) |

## Tech stack

- Kotlin
- Android SDK 34 / minSdk 26
- `InputMethodService` + custom `ViewGroup`
- Android `WebView`
- Gradle 8.0 + Android Gradle Plugin 8.1.0

## Build

### Requirements

- JDK 17 (JDK 18 also tested)
- Android SDK Platform 34
- Android Build-Tools 34.0.0
- Gradle Wrapper 8.0 (included)

### Debug APK

```bash
git clone <your-repository-url> DualModeIME
cd DualModeIME
./gradlew :app:assembleDebug
```

Output:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### Release APK

The repository **does not contain** a signing key. To sign a release build:

```bash
cp keystore.properties.example keystore.properties
# fill in your own keystore details
./gradlew :app:assembleRelease
```

Without `keystore.properties`, the release task still works but produces:

```text
app/build/outputs/apk/release/app-release-unsigned.apk
```

`keystore.properties`, `*.jks`, and `*.keystore` are ignored by git. Never commit real signing credentials.

## Install and enable

### Install

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

You can also copy the APK to the device and install it manually. The repository contains source only; distribute binaries through GitHub Releases if needed.

After the first install, wait 1–2 seconds so the system can scan the IME service.

### Enable

1. Open the **DualMode IME** app.
2. Tap **1. 启用输入法** to open the system on-screen keyboard settings.
3. Enable **双模输入法（键盘 + 网页）**.
4. Return to the app, tap **2. 选择输入法**, and select **双模输入法** in the system keyboard picker.
5. Tap **3. 聚焦测试输入框** to run the acceptance test.

Typical OEM path: Settings → System → Languages & input → On-screen keyboard → Manage keyboards.

### adb quick enable

```bash
adb shell ime enable com.example.imebrowser/.ImeBrowserService
adb shell ime set com.example.imebrowser/.ImeBrowserService
adb shell ime list -s
adb shell settings get secure default_input_method
```

> After reinstalling the APK, some systems reset the default IME to Gboard. Run `ime set` again.

## Usage

### Pinyin / English

1. Tap any text field to show DualMode IME.
2. With the badge showing **中**, type `nihao`. The candidate bar shows `1 你好`; tap it or press Space.
3. Tap **中/EN** or the badge to switch to English.
4. Tap **符** for digits/symbols, **ABC** to return.
5. Enter triggers the editor's `IME_ACTION` when available; otherwise it inserts a newline.

### Browser

1. Tap **网页** at the top-right of the keyboard.
2. The IME window expands into a browser; the target app remains in the foreground and the IME stays open.
3. Tap a home tile, or tap the address bar and type a URL/search query.
4. Tap **⌨ 键盘** to return; tap **网页** again to restore the same page and scroll position.
5. System Back is handled as: address editor → WebView back → keyboard.

## Architecture

```text
InputMethodService
└── ImeRootView                 // single IME root view
    ├── KeyboardPane            // keyboard, candidates, symbols
    └── BrowserPane             // WebView, toolbar, address mini keyboard
```

- `ImeBrowserService` owns `InputConnection`, pinyin composing state, window sizing, and mode changes.
- `ImeRootView` holds both panes; switching modes only toggles `visibility`.
- `BrowserPane` owns the single WebView, pausing/resuming it with the browser mode while preserving state.
- `PinyinEngine` loads generated TSV candidate tables from assets and computes candidates locally.
- `UrlTools` normalizes addresses and builds search URLs.
- `MainActivity` provides setup guidance and a real EditText for testing.

Window sizing:

- `onEvaluateFullscreenMode()` returns `false` to avoid extract/fullscreen mode.
- Keyboard ≈ 35% of screen height, browser ≈ 69% (landscape ≈ 56% / 86%).
- `onMeasure()` + `Window.setLayout()` enforce the target height.
- At least 48dp is reserved for the navigation bar.
- `onComputeInsets()` updates `contentTopInsets` so the target app resizes.

## Project layout

```text
DualModeIME/
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── assets/                  # home, offline test page, pinyin tables
│   ├── java/com/example/imebrowser/
│   │   ├── ImeBrowserService.kt
│   │   ├── ImeRootView.kt
│   │   ├── KeyboardPane.kt
│   │   ├── BrowserPane.kt
│   │   ├── PinyinEngine.kt
│   │   ├── UrlTools.kt
│   │   ├── MainActivity.kt
│   │   └── Ui.kt
│   └── res/                     # IME XML, theme, strings, icons
├── docs/screenshots/
├── tools/generate_pinyin_dict.py
├── TESTING.md
├── NOTICE.md
├── CONTRIBUTING.md
└── README.md / README.en.md
```

## Testing

Tested on Pixel 5 emulator / Android 14 (API 34) / 1080×2340 / 440 dpi:

- Pinyin `nihao` → 你好, candidate tap and Space commit;
- English `hello`;
- digits, symbols, backspace, space, Enter;
- **网页** switches to a WebView inside the IME window;
- address `example.com` loads successfully;
- scrolling, link click, IANA navigation, WebView back;
- keyboard ↔ browser preserves URL, history, and scroll position;
- system Back three-level handling;
- landscape keyboard and browser;
- offline test-page JavaScript counter.

See [TESTING.md](TESTING.md) for details (written in Chinese).

## Known limitations

1. **Web forms cannot invoke the system soft keyboard.** The Android IME window is `FLAG_NOT_FOCUSABLE`, so it cannot be an input target. Web form fields can receive WebView-internal focus but not system IME text. Address input is supported by the in-IME mini keyboard. This is a platform constraint of WebView-inside-IME designs.
2. The pinyin dictionary is small and offline: no cloud suggestions, long-sentence correction, or user-frequency learning.
3. No downloads, file chooser, popups, tabs, or incognito mode; these are blocked.
4. Only `http(s)` is allowed; `intent://`, `mailto:`, and other schemes are blocked.
5. The address mini keyboard is ASCII; use English keywords or paste a Chinese query from another field.
6. Cleartext traffic is enabled for ordinary http pages; tighten this for production.
7. OEM-specific IME window sizing may need adjustment on real devices.

## Privacy and security

- Only the `INTERNET` permission is requested.
- No storage, contacts, location, camera, microphone, or accessibility permissions.
- No analytics, ads, or cloud-IME SDK.
- Pinyin candidates are computed locally; typed text is delivered only to the current app through `InputConnection`.
- WebView local-file access, mixed content, and SSL errors are blocked; external schemes are intercepted.
- Downloads, popups, and camera/microphone permission requests are denied.
- `allowBackup=false`.
- Browsing makes normal network requests; cookies are managed by the system WebView and can be cleared via app storage settings.

## Responsible use

This project is for technical research, IME development, and WebView integration learning. Do not:

- use it to search for answers during exams, assessments, certifications, or invigilated activities;
- bypass proctoring, split-screen detection, app detection, or other exam-security mechanisms;
- violate school, institutional, platform, or legal rules.

“Not Android split-screen” does **not** mean “undetectable by proctoring systems.” Follow the rules of your exam.

## License and third-party notices

- Project code: [MIT](LICENSE).
- Pinyin tables were generated with [jieba](https://github.com/fxsjy/jieba) (MIT) and [pypinyin](https://github.com/mozillazg/python-pinyin) (MIT).
- See [NOTICE.md](NOTICE.md) for details.
