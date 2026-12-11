# Contributing

Thanks for taking a look at DualMode IME.

## Responsible use

This project is for Android IME / WebView integration research and learning. Contributions that help exam cheating, proctoring evasion, split-screen/app detection bypass, or other academic-integrity violations will not be accepted.

## Development setup

Requirements:

- JDK 17+
- Android SDK Platform 34
- Android Build-Tools 34.0.0

Build:

```bash
./gradlew :app:assembleDebug
```

Install and test on a device/emulator:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell ime enable com.example.imebrowser/.ImeBrowserService
adb shell ime set com.example.imebrowser/.ImeBrowserService
```

## Code style

- Kotlin, 4-space indentation, no wildcard imports.
- Keep the input method independent of Activities: browser UI belongs inside `BrowserPane` / `ImeRootView`.
- Do not add analytics, ad, cloud-IME, or accessibility-service dependencies.
- Do not commit signing keys, keystore passwords, `local.properties`, or build outputs.
- Add comments only where the platform behavior is non-obvious (IME window sizing, WebView focus, `InputConnection`).
- Update both `README.md` and `README.en.md` for user-visible behavior changes.
- Update `TESTING.md` when adding a feature that needs device verification.

## Pull request checklist

- [ ] `./gradlew :app:assembleDebug` passes.
- [ ] `./gradlew :app:assembleRelease` produces an unsigned APK, or a locally signed APK if `keystore.properties` exists.
- [ ] No secrets or generated binaries are staged.
- [ ] Keyboard, browser mode, address input, and Back handling were smoke-tested.
- [ ] README / TESTING docs are updated.

## Reporting issues

Please include:

- Device and Android version
- Whether the default IME was selected
- Reproduction steps
- `adb logcat` around the failure
- Screenshot or screen recording if the issue is visual

Do not include personal data, exam content, or credentials in reports.
