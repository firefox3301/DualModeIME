package com.example.imebrowser

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.Toast

/**
 * The IME service. Its input view is a single window that hosts both the
 * keyboard and a WebView-based browser.
 */
class ImeBrowserService : InputMethodService() {

    private var rootView: ImeRootView? = null
    private var pinyinEngine: PinyinEngine? = null
    private lateinit var prefs: SharedPreferences

    private var chinese = true
    private var composing = ""
    private var candidates: List<String> = emptyList()
    private var mode = ImeRootView.Mode.KEYBOARD
    private var appliedHeight = -1

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        chinese = prefs.getBoolean(KEY_CHINESE, true)
        pinyinEngine = PinyinEngine(this).also { it.load() }
    }

    override fun onCreateInputView(): View {
        rootView?.destroy()
        rootView = null
        mode = ImeRootView.Mode.KEYBOARD
        appliedHeight = -1
        composing = ""
        candidates = emptyList()

        val view = ImeRootView(this)
        rootView = view
        view.setChinese(chinese)
        view.renderInput(composing, candidates, chinese)
        view.post { applyWindowSize(force = true) }
        return view
    }

    override fun onCreateCandidatesView(): View? = null

    override fun onStartInput(info: EditorInfo?, restarting: Boolean) {
        super.onStartInput(info, restarting)
        if (!restarting) {
            composing = ""
            candidates = emptyList()
        }
        rootView?.renderInput(composing, candidates, chinese)
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        rootView?.setChinese(chinese)
        rootView?.renderInput(composing, candidates, chinese)
        applyWindowSize(force = true)
    }

    override fun onFinishInput() {
        try {
            currentInputConnection?.finishComposingText()
        } catch (_: Throwable) {
            // The target editor may already be gone.
        }
        composing = ""
        candidates = emptyList()
        rootView?.renderInput(composing, candidates, chinese)
        super.onFinishInput()
    }

    override fun onWindowShown() {
        super.onWindowShown()
        rootView?.onImeWindowShown()
        applyWindowSize(force = true)
    }

    override fun onWindowHidden() {
        rootView?.onImeWindowHidden()
        super.onWindowHidden()
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onConfigureWindow(window: android.view.Window?, isFullscreen: Boolean, isCandidatesOnly: Boolean) {
        super.onConfigureWindow(window, isFullscreen, isCandidatesOnly)
        // The framework may recompute the window after this callback; a short
        // post keeps our mode-specific height authoritative.
        window?.decorView?.post { applyWindowSize(force = false) }
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        if (!isFullscreenMode) {
            // The browser is intentionally taller than a normal keyboard.
            // Tell the app where the visible IME content starts so it can
            // resize/pan its own editor rather than being covered.
            outInsets.contentTopInsets = outInsets.visibleTopInsets
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (rootView?.handleHardwareKey(event) == true) return true
        if (keyCode == KeyEvent.KEYCODE_BACK && rootView?.handleBack() == true) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        rootView?.destroy()
        rootView = null
        super.onDestroy()
    }

    // ------------------------------------------------------------- navigation

    fun switchToBrowser() {
        if (mode == ImeRootView.Mode.BROWSER) return
        mode = ImeRootView.Mode.BROWSER
        try {
            currentInputConnection?.finishComposingText()
        } catch (_: Throwable) {
            // Ignore a stale connection.
        }
        composing = ""
        candidates = emptyList()
        rootView?.renderInput(composing, candidates, chinese)
        rootView?.applyMode(ImeRootView.Mode.BROWSER)
        applyWindowSize(force = true)
    }

    fun switchToKeyboard() {
        if (mode == ImeRootView.Mode.KEYBOARD) return
        mode = ImeRootView.Mode.KEYBOARD
        rootView?.applyMode(ImeRootView.Mode.KEYBOARD)
        applyWindowSize(force = true)
    }

    // ----------------------------------------------------------------- input

    fun handleChar(text: String) {
        if (text.isEmpty()) return
        val connection = currentInputConnection ?: return

        if (chinese && text.length == 1 && isAsciiLetter(text[0])) {
            if (composing.length >= MAX_COMPOSING) return
            composing += text[0].lowercaseChar()
            connection.setComposingText(composing, 1)
            refreshCandidates()
            return
        }

        if (composing.isNotEmpty()) {
            commitFirstCandidate(connection)
        }
        val output = if (chinese) mapChinesePunctuation(text) else text
        connection.commitText(output, 1)
    }

    fun handleBackspace() {
        val connection = currentInputConnection ?: return
        if (composing.isNotEmpty()) {
            composing = composing.dropLast(1)
            if (composing.isEmpty()) {
                connection.setComposingText("", 1)
            } else {
                connection.setComposingText(composing, 1)
            }
            refreshCandidates()
            return
        }
        val selected = try {
            connection.getSelectedText(0)
        } catch (_: Throwable) {
            null
        }
        if (!selected.isNullOrEmpty()) {
            connection.commitText("", 1)
            return
        }
        val deleted = try {
            connection.deleteSurroundingText(1, 0)
        } catch (_: Throwable) {
            false
        }
        if (!deleted) {
            connection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DEL))
            connection.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DEL))
        }
    }

    fun handleSpace() {
        val connection = currentInputConnection ?: return
        if (composing.isNotEmpty()) {
            commitFirstCandidate(connection)
        } else {
            connection.commitText(" ", 1)
        }
    }

    fun handleEnter() {
        val connection = currentInputConnection ?: return
        if (composing.isNotEmpty()) {
            commitFirstCandidate(connection)
        }
        if (!sendDefaultEditorAction(true)) {
            connection.commitText("\n", 1)
        }
    }

    fun toggleLanguage() {
        if (composing.isNotEmpty()) {
            try {
                currentInputConnection?.setComposingText("", 1)
            } catch (_: Throwable) {
                // Ignore.
            }
        }
        composing = ""
        candidates = emptyList()
        chinese = !chinese
        prefs.edit().putBoolean(KEY_CHINESE, chinese).apply()
        rootView?.setChinese(chinese)
        rootView?.renderInput(composing, candidates, chinese)
    }

    fun selectCandidate(index: Int) {
        val connection = currentInputConnection ?: return
        val candidate = candidates.getOrNull(index) ?: return
        connection.commitText(candidate, 1)
        composing = ""
        candidates = emptyList()
        rootView?.renderInput(composing, candidates, chinese)
    }

    private fun commitFirstCandidate(connection: InputConnection) {
        val candidate = candidates.firstOrNull() ?: composing
        if (candidate.isNotEmpty()) {
            connection.commitText(candidate, 1)
        }
        composing = ""
        candidates = emptyList()
        rootView?.renderInput(composing, candidates, chinese)
    }

    private fun refreshCandidates() {
        candidates = if (composing.isEmpty()) {
            emptyList()
        } else {
            pinyinEngine?.candidates(composing, 16) ?: listOf(composing)
        }
        rootView?.renderInput(composing, candidates, chinese)
    }

    private fun isAsciiLetter(c: Char): Boolean =
        c in 'a'..'z' || c in 'A'..'Z'

    private fun mapChinesePunctuation(text: String): String {
        if (text.length != 1) return text
        return when (text[0]) {
            ',' -> "，"
            '.' -> "。"
            '?' -> "？"
            '!' -> "！"
            ':' -> "："
            ';' -> "；"
            '(' -> "（"
            ')' -> "）"
            '"' -> "”"
            '\'' -> "’"
            else -> text
        }
    }

    // ----------------------------------------------------------------- window

    private fun desiredWindowHeight(): Int {
        val screenHeight = currentScreenHeight()
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val fraction = when {
            mode == ImeRootView.Mode.BROWSER && landscape -> 0.86f
            mode == ImeRootView.Mode.BROWSER -> 0.69f
            landscape -> 0.56f
            else -> 0.35f
        }
        val maxHeight = (screenHeight - dp(24f)).coerceAtLeast(dp(160f))
        val minimum = if (mode == ImeRootView.Mode.BROWSER) dp(360f) else dp(215f)
        return (screenHeight * fraction).toInt().coerceIn(
            minimum.coerceAtMost(maxHeight),
            maxHeight,
        )
    }

    private fun currentScreenHeight(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            return wm.currentWindowMetrics.bounds.height()
        }
        return resources.displayMetrics.heightPixels + navigationBarHeight(this)
    }

    private fun applyWindowSize(force: Boolean) {
        val root = rootView ?: return
        val height = desiredWindowHeight()
        if (!force && height == appliedHeight) {
            root.desiredHeight = height
            return
        }
        appliedHeight = height
        root.desiredHeight = height
        val params = root.layoutParams
        if (params != null) {
            params.height = height
            root.layoutParams = params
        } else {
            root.layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                height,
            )
        }
        root.minimumHeight = height
        root.requestLayout()
        try {
            window?.window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, height)
            window?.window?.setGravity(Gravity.BOTTOM)
        } catch (_: Throwable) {
            // The IME window may not be attached yet; onWindowShown retries.
        }
    }

    private fun dp(value: Float): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    fun showToast(message: String) {
        if (message.isBlank()) return
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val PREFS = "ime_settings"
        private const val KEY_CHINESE = "chinese"
        private const val MAX_COMPOSING = 32
    }
}
