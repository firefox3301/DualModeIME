package com.example.imebrowser

import android.content.Context
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout

/** Root view hosted by InputMethodService; swaps keyboard and browser in place. */
class ImeRootView(context: Context) : FrameLayout(context) {

    enum class Mode { KEYBOARD, BROWSER }

    private val service: ImeBrowserService = context as ImeBrowserService

    private val keyboard = KeyboardPane(context, object : KeyboardPane.Listener {
        override fun onChar(text: String) = service.handleChar(text)
        override fun onBackspace() = service.handleBackspace()
        override fun onSpace() = service.handleSpace()
        override fun onEnter() = service.handleEnter()
        override fun onToggleLanguage() = service.toggleLanguage()
        override fun onOpenBrowser() = service.switchToBrowser()
        override fun onCandidate(index: Int) = service.selectCandidate(index)
    })

    private val browser = BrowserPane(context, object : BrowserPane.Listener {
        override fun onCloseBrowser() = service.switchToKeyboard()
        override fun onToast(message: String) = service.showToast(message)
    })

    var mode: Mode = Mode.KEYBOARD
        private set

    /** Enforced by onMeasure so the IME window can grow for the browser. */
    var desiredHeight: Int = 0

    init {
        setBackgroundColor(Palette.BG)
        isFocusable = false
        isFocusableInTouchMode = false
        val systemNavHeight = maxOf(navigationBarHeight(context), dp(48f))
        setPadding(0, 0, 0, systemNavHeight)
        addView(
            keyboard,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
        addView(
            browser,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
        browser.visibility = View.GONE
        keyboard.visibility = View.VISIBLE

        // IME windows are laid out edge-to-edge on modern Android. Reserve the
        // navigation-bar inset so the bottom key row is never hidden behind it.
        setOnApplyWindowInsetsListener { _, insets ->
            val bottom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetBottom
            }
            val reserved = maxOf(systemNavHeight, bottom)
            if (paddingBottom != reserved) {
                setPadding(0, 0, 0, reserved)
            }
            insets
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val target = if (desiredHeight > 0) {
            MeasureSpec.makeMeasureSpec(desiredHeight, MeasureSpec.EXACTLY)
        } else {
            heightMeasureSpec
        }
        super.onMeasure(widthMeasureSpec, target)
    }

    fun applyMode(newMode: Mode) {
        if (mode == newMode) return
        mode = newMode
        if (newMode == Mode.BROWSER) {
            keyboard.visibility = View.GONE
            browser.visibility = View.VISIBLE
            browser.onShown()
            browser.requestLayout()
        } else {
            browser.onHidden()
            browser.visibility = View.GONE
            keyboard.showLetters()
            keyboard.visibility = View.VISIBLE
            keyboard.requestLayout()
        }
        requestLayout()
    }

    fun setChinese(chinese: Boolean) = keyboard.setChinese(chinese)

    fun renderInput(composing: String, candidates: List<String>, chinese: Boolean) =
        keyboard.renderInput(composing, candidates, chinese)

    fun handleBack(): Boolean {
        if (mode == Mode.BROWSER) {
            if (browser.handleBack()) return true
            service.switchToKeyboard()
            return true
        }
        return keyboard.handleBack()
    }

    fun handleHardwareKey(event: android.view.KeyEvent): Boolean =
        mode == Mode.BROWSER && browser.handleHardwareKey(event)

    fun onImeWindowShown() {
        if (mode == Mode.BROWSER) browser.onShown()
    }

    fun onImeWindowHidden() {
        browser.onHidden()
    }

    fun destroy() {
        browser.destroy()
    }
}
