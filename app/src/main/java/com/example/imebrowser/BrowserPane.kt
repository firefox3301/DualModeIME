package com.example.imebrowser

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Build
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

/**
 * Browser half of the IME window. The WebView lives inside the input method's
 * own window for its entire lifetime; switching back to the keyboard only
 * changes visibility, so page state and history are preserved.
 */
class BrowserPane(context: Context, private val listener: Listener) : LinearLayout(context) {

    interface Listener {
        fun onCloseBrowser()
        fun onToast(message: String)
    }

    private val backButton: TextView
    private val forwardButton: TextView
    private val reloadButton: TextView
    private val addressChip: TextView
    private val progress: ProgressBar
    private val content: FrameLayout
    private lateinit var errorPanel: LinearLayout
    private lateinit var errorTitle: TextView
    private lateinit var errorMessage: TextView
    private lateinit var addressOverlay: LinearLayout
    private lateinit var addressText: TextView
    private lateinit var miniKeyboard: LinearLayout

    private var webView: WebView? = null
    private var addressVisible = false
    private var addressBuffer = ""
    private var miniShift = false
    private var internalPage: String? = null
    private var destroyed = false

    init {
        orientation = VERTICAL
        setBackgroundColor(Palette.LIGHT_SURFACE)

        // ------------------------------------------------------------ toolbar
        val toolbar = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6f), dp(5f), dp(6f), dp(5f))
            setBackgroundColor(Palette.TOOLBAR)
        }

        backButton = navButton("‹", "后退") { if (webView?.canGoBack() == true) webView?.goBack() }
        forwardButton = navButton("›", "前进") { if (webView?.canGoForward() == true) webView?.goForward() }
        reloadButton = navButton("⟳", "刷新") { reloadPage() }
        toolbar.addView(backButton, LinearLayout.LayoutParams(dp(34f), dp(34f)))
        toolbar.addView(forwardButton, LinearLayout.LayoutParams(dp(34f), dp(34f)))
        toolbar.addView(reloadButton, LinearLayout.LayoutParams(dp(34f), dp(34f)))

        addressChip = makeText(context, "主页", 12f, Palette.TEXT).apply {
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
            setPadding(dp(11f), 0, dp(11f), 0)
            background = rippleDrawable(Palette.SURFACE_2, Palette.KEY_PRESSED, 9f)
            isClickable = true
            isFocusable = false
            contentDescription = "地址栏，点击输入网址或搜索词"
            setOnClickListener {
                performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                openAddressEditor()
            }
        }
        toolbar.addView(
            addressChip,
            LinearLayout.LayoutParams(0, dp(34f), 1f).apply {
                marginStart = dp(4f)
                marginEnd = dp(4f)
            },
        )

        val keyboardButton = makeText(context, "⌨ 键盘", 12f, Palette.INK, bold = true).apply {
            gravity = Gravity.CENTER
            background = rippleDrawable(Palette.ACCENT, 0xFF8DEAF3.toInt(), 9f)
            isClickable = true
            isFocusable = false
            contentDescription = "返回普通键盘"
            setOnClickListener {
                performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                listener.onCloseBrowser()
            }
        }
        toolbar.addView(keyboardButton, LinearLayout.LayoutParams(dp(68f), dp(34f)))
        addView(toolbar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(46f)))

        progress = ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            progressTintList = ColorStateList.valueOf(Palette.ACCENT)
            progressBackgroundTintList = ColorStateList.valueOf(Palette.SURFACE_2)
            visibility = View.GONE
        }
        addView(progress, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(2f)))

        // ------------------------------------------------------------ content
        content = FrameLayout(context).apply {
            setBackgroundColor(Palette.LIGHT_SURFACE)
        }
        addView(content, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        buildErrorPanel()
        content.addView(
            errorPanel,
            FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT),
        )

        buildAddressOverlay()
        content.addView(
            addressOverlay,
            FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT),
        )

        createWebView()
        loadHome()
        updateNavigation()
    }

    // -------------------------------------------------------------- public API

    fun onShown() {
        if (destroyed) return
        webView?.onResume()
        webView?.resumeTimers()
        webView?.requestLayout()
        updateNavigation()
    }

    fun onHidden() {
        if (destroyed) return
        hideAddressEditor()
        webView?.onPause()
        webView?.pauseTimers()
        webView?.clearFocus()
    }

    /** @return true when consumed by the address editor or WebView history. */
    fun handleBack(): Boolean {
        if (addressVisible) {
            hideAddressEditor()
            return true
        }
        val current = webView
        if (current != null && current.canGoBack()) {
            current.goBack()
            return true
        }
        return false
    }

    fun handleHardwareKey(event: KeyEvent): Boolean {
        if (!addressVisible) return false
        if (event.action != KeyEvent.ACTION_DOWN) return true
        when (event.keyCode) {
            KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> hideAddressEditor()
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> navigateFromAddress()
            KeyEvent.KEYCODE_DEL -> backspaceAddress()
            KeyEvent.KEYCODE_SPACE -> appendAddress(" ")
            else -> {
                val c = event.unicodeChar.toChar()
                if (!c.isISOControl()) appendAddress(c.toString())
            }
        }
        return true
    }

    fun destroy() {
        destroyed = true
        hideAddressEditor()
        val current = webView
        webView = null
        if (current != null) {
            try {
                content.removeView(current)
                current.stopLoading()
                current.loadUrl("about:blank")
                current.clearHistory()
                current.removeAllViews()
                current.destroy()
            } catch (_: Throwable) {
                // The IME is going away; there is nothing left to recover.
            }
        }
    }

    // ---------------------------------------------------------------- WebView

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView() {
        val view = try {
            WebView(context)
        } catch (t: Throwable) {
            showError("WebView 不可用", "设备缺少 Android System WebView 或 WebView 初始化失败：${t.message}")
            return
        }
        webView = view
        view.setBackgroundColor(Palette.LIGHT_SURFACE)
        view.isVerticalScrollBarEnabled = true
        view.isHorizontalScrollBarEnabled = false
        view.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        val settings: WebSettings = view.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.setSupportMultipleWindows(false)
        settings.loadsImagesAutomatically = true
        settings.mediaPlaybackRequiresUserGesture = true
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.setSupportZoom(true)
        settings.textZoom = 100
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.setGeolocationEnabled(false)
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.userAgentString = settings.userAgentString + " DualModeIME/1.0"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.safeBrowsingEnabled = true
        }

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, true)

        view.webViewClient = object : WebViewClient() {
            @Deprecated("Deprecated in Android 24")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                return url != null && handleUrl(url)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?,
            ): Boolean {
                val url = request?.url?.toString() ?: return true
                return handleUrl(url)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                if (destroyed) return
                progress.visibility = View.VISIBLE
                progress.progress = 0
                errorPanel.visibility = View.GONE
                view?.visibility = View.VISIBLE
                when {
                    url?.startsWith("https://ime.local/test") == true -> {
                        internalPage = "test"
                        addressChip.text = "内置测试页"
                    }
                    url?.startsWith("https://ime.local/home") == true -> {
                        internalPage = "home"
                        addressChip.text = "主页"
                    }
                    !UrlTools.isInternalUrl(url) -> {
                        internalPage = null
                        addressChip.text = prettyUrl(url)
                    }
                }
                updateNavigation()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (destroyed) return
                progress.visibility = View.GONE
                if (internalPage == null && !UrlTools.isInternalUrl(url)) {
                    addressChip.text = prettyUrl(url)
                }
                updateNavigation()
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                updateNavigation()
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?,
            ) {
                if (request?.isForMainFrame == true) {
                    val description = error?.description?.toString().orEmpty()
                    showError("网页加载失败", description.ifBlank { "请检查网络连接后重试。" })
                }
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: android.net.http.SslError?,
            ) {
                handler?.cancel()
                showError("HTTPS 证书错误", "为保护数据安全，已阻止加载该网页。")
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: android.webkit.RenderProcessGoneDetail?,
            ): Boolean {
                showError("网页进程已退出", "浏览器渲染进程异常终止。请返回键盘后重新进入网页模式。")
                return true
            }
        }

        view.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                if (newProgress in 1..99) {
                    progress.visibility = View.VISIBLE
                    progress.progress = newProgress
                } else {
                    progress.visibility = View.GONE
                }
            }

            override fun onJsAlert(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?,
            ): Boolean {
                listener.onToast(message.orEmpty())
                result?.confirm()
                return true
            }

            override fun onJsConfirm(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?,
            ): Boolean {
                listener.onToast(message.orEmpty())
                result?.cancel()
                return true
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                request?.deny()
            }
        }

        view.setDownloadListener(DownloadListener { _, _, _, _, _ ->
            listener.onToast("当前版本暂不支持文件下载")
        })

        content.addView(
            view,
            0,
            FrameLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT),
        )
        if (BuildConfig.DEBUG) {
            WebView.setWebContentsDebuggingEnabled(true)
        }
    }

    /** @return true when the navigation was handled or blocked. */
    private fun handleUrl(url: String): Boolean {
        if (url.startsWith("https://ime.local/test")) {
            loadAssetPage("test.html", "test")
            return true
        }
        if (url.startsWith("https://ime.local/")) {
            loadHome()
            return true
        }
        val scheme = try {
            android.net.Uri.parse(url).scheme?.lowercase()
        } catch (_: Throwable) {
            null
        }
        if (scheme != "http" && scheme != "https") {
            listener.onToast("已拦截非网页链接")
            return true
        }
        internalPage = null
        return false
    }

    private fun loadHome() {
        internalPage = "home"
        addressChip.text = "主页"
        val html = readAsset("home.html")
        webView?.loadDataWithBaseURL(
            "https://ime.local/home",
            html,
            "text/html",
            "UTF-8",
            null,
        )
        updateNavigation()
    }

    private fun loadAssetPage(assetName: String, page: String) {
        internalPage = page
        addressChip.text = if (page == "test") "内置测试页" else "主页"
        val html = readAsset(assetName)
        webView?.loadDataWithBaseURL(
            "https://ime.local/$page",
            html,
            "text/html",
            "UTF-8",
            null,
        )
        updateNavigation()
    }

    private fun readAsset(name: String): String = try {
        context.assets.open(name).bufferedReader().use { it.readText() }
    } catch (_: Throwable) {
        "<html><body style='font-family:sans-serif;padding:24px'><h2>页面资源缺失</h2><p>请重新安装应用。</p></body></html>"
    }

    private fun reloadPage() {
        val current = webView ?: return
        errorPanel.visibility = View.GONE
        current.visibility = View.VISIBLE
        when (internalPage) {
            "home" -> loadHome()
            "test" -> loadAssetPage("test.html", "test")
            else -> current.reload()
        }
    }

    private fun updateNavigation() {
        val current = webView
        val canBack = current?.canGoBack() == true
        val canForward = current?.canGoForward() == true
        backButton.isEnabled = canBack
        forwardButton.isEnabled = canForward
        backButton.alpha = if (canBack) 1f else 0.3f
        forwardButton.alpha = if (canForward) 1f else 0.3f
        reloadButton.alpha = 1f
    }

    private fun prettyUrl(url: String?): String {
        if (url.isNullOrBlank()) return "主页"
        if (internalPage == "home" || url.startsWith("https://ime.local/home")) return "主页"
        if (internalPage == "test" || url.startsWith("https://ime.local/test")) return "内置测试页"
        val trimmed = url.removePrefix("https://").removePrefix("http://")
        return if (trimmed.isBlank()) url else trimmed
    }

    private fun navButton(label: String, description: String, action: () -> Unit): TextView =
        makeText(context, label, 24f, Palette.TEXT).apply {
            gravity = Gravity.CENTER
            background = rippleDrawable(0x00000000, 0x33FFFFFF, 8f)
            isClickable = true
            isFocusable = false
            contentDescription = description
            setOnClickListener {
                performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                action()
            }
        }

    // -------------------------------------------------------------- error panel

    private fun buildErrorPanel() {
        errorPanel = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(26f), dp(24f), dp(26f), dp(24f))
            setBackgroundColor(Palette.LIGHT_BG)
            visibility = View.GONE
        }
        val icon = makeText(context, "⚠", 34f, Palette.ACCENT_DEEP).apply {
            gravity = Gravity.CENTER
        }
        errorTitle = makeText(context, "网页加载失败", 18f, Palette.LIGHT_TEXT, bold = true).apply {
            gravity = Gravity.CENTER
        }
        errorMessage = makeText(context, "", 13f, Palette.LIGHT_MUTED).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8f), 0, dp(18f))
        }
        val retry = makeText(context, "重新加载", 14f, 0xFFFFFFFF.toInt(), bold = true).apply {
            gravity = Gravity.CENTER
            background = rippleDrawable(Palette.ACCENT_DEEP, 0xFF0B6B77.toInt(), 10f)
            isClickable = true
            setPadding(dp(22f), dp(10f), dp(22f), dp(10f))
            setOnClickListener {
                errorPanel.visibility = View.GONE
                webView?.visibility = View.VISIBLE
                reloadPage()
            }
        }
        errorPanel.addView(icon, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(44f)))
        errorPanel.addView(errorTitle, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        errorPanel.addView(errorMessage, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        errorPanel.addView(retry, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(40f)))
    }

    private fun showError(title: String, message: String) {
        errorTitle.text = title
        errorMessage.text = message
        errorPanel.visibility = View.VISIBLE
        progress.visibility = View.GONE
    }

    // ------------------------------------------------------------ address editor

    private fun buildAddressOverlay() {
        addressOverlay = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(16f), dp(14f), dp(16f), dp(12f))
            setBackgroundColor(Palette.LIGHT_BG)
            visibility = View.GONE
        }

        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = makeText(context, "地址 / 搜索", 16f, Palette.LIGHT_TEXT, bold = true)
        val close = makeText(context, "关闭", 13f, Palette.ACCENT_DEEP, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(10f), dp(4f), dp(4f), dp(4f))
            isClickable = true
            setOnClickListener { hideAddressEditor() }
        }
        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(close, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(32f)))

        addressText = makeText(context, "", 17f, Palette.LIGHT_TEXT).apply {
            gravity = Gravity.CENTER_VERTICAL
            typeface = Typeface.create("monospace", Typeface.NORMAL)
            setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
            background = roundedDrawable(Palette.LIGHT_SURFACE, 10f, Palette.LIGHT_LINE)
            minHeight = dp(52f)
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
        }

        val hint = makeText(
            context,
            "支持 https://、域名或搜索关键词 · 使用下方内置键盘",
            11f,
            Palette.LIGHT_MUTED,
        ).apply {
            setPadding(dp(2f), dp(7f), 0, dp(6f))
        }

        miniKeyboard = LinearLayout(context).apply {
            orientation = VERTICAL
        }

        addressOverlay.addView(header, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(32f)))
        addressOverlay.addView(
            addressText,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6f)
            },
        )
        addressOverlay.addView(hint, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        addressOverlay.addView(
            View(context),
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f),
        )
        addressOverlay.addView(
            miniKeyboard,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT),
        )
        rebuildMiniKeyboard()
    }

    private fun openAddressEditor() {
        addressVisible = true
        addressBuffer = currentEditableUrl()
        addressOverlay.visibility = View.VISIBLE
        renderAddress()
    }

    private fun hideAddressEditor() {
        addressVisible = false
        addressOverlay.visibility = View.GONE
    }

    private fun currentEditableUrl(): String {
        if (internalPage != null) return ""
        return webView?.url.orEmpty().takeIf { it.startsWith("http") }.orEmpty()
    }

    private fun appendAddress(text: String) {
        if (addressBuffer.length >= 512) return
        addressBuffer += text
        renderAddress()
    }

    private fun backspaceAddress() {
        if (addressBuffer.isNotEmpty()) {
            addressBuffer = addressBuffer.dropLast(1)
            renderAddress()
        }
    }

    private fun renderAddress() {
        if (addressBuffer.isEmpty()) {
            addressText.text = "输入网址或搜索关键词…"
            addressText.setTextColor(Palette.LIGHT_MUTED)
        } else {
            addressText.text = addressBuffer
            addressText.setTextColor(Palette.LIGHT_TEXT)
        }
    }

    private fun navigateFromAddress() {
        val target = UrlTools.normalize(addressBuffer)
        if (target == null) {
            listener.onToast("请输入网址或搜索关键词")
            return
        }
        hideAddressEditor()
        if (target.startsWith("https://ime.local/test")) {
            loadAssetPage("test.html", "test")
        } else if (target.startsWith("https://ime.local/")) {
            loadHome()
        } else {
            internalPage = null
            webView?.loadUrl(target)
        }
    }

    private fun rebuildMiniKeyboard() {
        miniKeyboard.removeAllViews()
        val rows = listOf(
            "1234567890".map { it.toString() }.map { miniCharKey(it) },
            "qwertyuiop".map { it.toString() }.map { miniLetterKey(it[0]) },
            ("asdfghjkl".map { it.toString() } + ":").map { miniLetterOrSymbolKey(it) },
            (listOf("⇧") + "zxcvbnm".map { it.toString() } + listOf(".", "/"))
                .map { miniLetterOrSymbolKey(it) },
            listOf(
                miniActionKey("取消", 0.95f, false) { hideAddressEditor() },
                miniActionKey("清空", 0.8f, false) {
                    addressBuffer = ""
                    renderAddress()
                },
                miniActionKey("粘贴", 0.8f, false) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    val text = clipboard?.primaryClip
                        ?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)
                        ?.coerceToText(context)
                        ?.toString()
                    if (!text.isNullOrBlank()) {
                        addressBuffer = text.trim().take(512)
                        renderAddress()
                    } else {
                        listener.onToast("剪贴板中没有可粘贴的文本")
                    }
                },
                miniActionKey("空格", 1.2f, false) { appendAddress(" ") },
                miniActionKey("⌫", 0.8f, false) { backspaceAddress() },
                miniActionKey("前往", 1.3f, true) { navigateFromAddress() },
            ),
        )

        rows.forEachIndexed { index, specs ->
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER
            }
            miniKeyboard.addView(
                row,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(35f)).apply {
                    if (index > 0) topMargin = dp(4f)
                },
            )
            specs.forEach { (label, weight, action, accent) ->
                val key = makeText(
                    context,
                    label,
                    if (label.length > 1) 13f else 17f,
                    if (accent) 0xFFFFFFFF.toInt() else Palette.LIGHT_TEXT,
                    bold = accent || label == "前往",
                ).apply {
                    gravity = Gravity.CENTER
                    background = if (accent) {
                        rippleDrawable(Palette.ACCENT_DEEP, 0xFF0B6B77.toInt(), 7f)
                    } else {
                        rippleDrawable(Palette.LIGHT_SURFACE, 0xFFE1F5F8.toInt(), 7f, Palette.LIGHT_LINE)
                    }
                    isClickable = true
                    isFocusable = false
                    setOnClickListener {
                        performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
                        action()
                    }
                }
                row.addView(
                    key,
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, weight).apply {
                        marginStart = dp(2f)
                        marginEnd = dp(2f)
                    },
                )
            }
        }
    }

    private data class MiniKey(
        val label: String,
        val weight: Float,
        val action: () -> Unit,
        val accent: Boolean = false,
    )

    private fun miniCharKey(value: String): MiniKey =
        MiniKey(value, 1f, { appendAddress(value) })

    private fun miniLetterKey(letter: Char): MiniKey {
        val display = if (miniShift) letter.uppercaseChar().toString() else letter.toString()
        return MiniKey(display, 1f, {
            appendAddress(display)
            if (miniShift) {
                miniShift = false
                rebuildMiniKeyboard()
            }
        })
    }

    private fun miniLetterOrSymbolKey(label: String): MiniKey {
        if (label == "⇧") {
            return MiniKey(
                if (miniShift) "⇪" else "⇧",
                1.05f,
                {
                    miniShift = !miniShift
                    rebuildMiniKeyboard()
                },
            )
        }
        val value = if (label.length == 1 && label[0].isLetter()) {
            if (miniShift) label.uppercase() else label
        } else {
            label
        }
        return MiniKey(value, 1f, {
            appendAddress(value)
            if (miniShift && label.length == 1 && label[0].isLetter()) {
                miniShift = false
                rebuildMiniKeyboard()
            }
        })
    }

    private fun miniActionKey(
        label: String,
        weight: Float,
        accent: Boolean,
        action: () -> Unit,
    ): MiniKey = MiniKey(label, weight, action, accent)
}
