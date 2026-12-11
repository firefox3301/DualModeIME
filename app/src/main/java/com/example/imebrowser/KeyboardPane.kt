package com.example.imebrowser

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The keyboard half of the IME window. It owns no InputConnection state;
 * all text actions are delegated to [Listener] (the InputMethodService).
 */
class KeyboardPane(context: Context, private val listener: Listener) : LinearLayout(context) {

    interface Listener {
        fun onChar(text: String)
        fun onBackspace()
        fun onSpace()
        fun onEnter()
        fun onToggleLanguage()
        fun onOpenBrowser()
        fun onCandidate(index: Int)
    }

    private enum class KeyStyle { NORMAL, ALT, ACCENT, GHOST }

    private data class KeySpec(
        val label: String,
        val weight: Float = 1f,
        val style: KeyStyle = KeyStyle.NORMAL,
        val sizeSp: Float = 19f,
        val action: () -> Unit,
    )

    private val langBadge: TextView
    private val composingText: TextView
    private val candidateStrip: LinearLayout
    private val candidateScroll: HorizontalScrollView
    private val webButton: TextView
    private val keysContainer: LinearLayout

    private var lettersShown = true
    private var shifted = false
    private var chinese = true
    private var composing = ""
    private var candidates: List<String> = emptyList()

    init {
        orientation = VERTICAL
        setBackgroundColor(Palette.BG)

        val topRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6f), dp(4f), dp(6f), dp(4f))
            setBackgroundColor(Palette.BG)
        }

        langBadge = makeText(context, "中", 14f, Palette.INK, bold = true).apply {
            gravity = Gravity.CENTER
            background = rippleDrawable(Palette.ACCENT, 0xFF8DEAF3.toInt(), 8f)
            isClickable = true
            isFocusable = false
            contentDescription = "切换中文或英文输入"
            setOnClickListener {
                haptic()
                listener.onToggleLanguage()
            }
        }
        topRow.addView(
            langBadge,
            LinearLayout.LayoutParams(dp(42f), dp(34f)).apply { marginEnd = dp(4f) },
        )

        composingText = makeText(context, "", 15f, Palette.ACCENT, bold = true).apply {
            maxLines = 1
            maxWidth = dp(72f)
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(dp(5f), 0, dp(5f), 0)
            typeface = Typeface.create("monospace", Typeface.BOLD)
        }
        topRow.addView(
            composingText,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT).apply {
                marginEnd = dp(2f)
            },
        )

        candidateStrip = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        candidateScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(
                candidateStrip,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT),
            )
        }
        topRow.addView(
            candidateScroll,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f),
        )

        webButton = makeText(context, "网页", 13f, Palette.INK, bold = true).apply {
            gravity = Gravity.CENTER
            background = rippleDrawable(Palette.WARM, 0xFFFFE0A6.toInt(), 8f)
            isClickable = true
            isFocusable = false
            contentDescription = "把输入法窗口切换为网页浏览器"
            setOnClickListener {
                haptic()
                listener.onOpenBrowser()
            }
        }
        topRow.addView(
            webButton,
            LinearLayout.LayoutParams(dp(58f), dp(34f)).apply { marginStart = dp(4f) },
        )

        addView(topRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(44f)))

        keysContainer = LinearLayout(context).apply {
            orientation = VERTICAL
            setPadding(dp(3f), dp(5f), dp(3f), dp(7f))
        }
        addView(keysContainer, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))

        renderCandidates()
        showLetters()
    }

    // ---------------------------------------------------------------- public

    fun setChinese(value: Boolean) {
        chinese = value
        langBadge.text = if (chinese) "中" else "EN"
        langBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (chinese) 14f else 12f)
        renderCandidates()
    }

    fun renderInput(composing: String, candidates: List<String>, chinese: Boolean) {
        this.composing = composing
        this.candidates = candidates
        setChinese(chinese)
        composingText.text = composing
        composingText.visibility = if (composing.isEmpty()) View.GONE else View.VISIBLE
        renderCandidates()
    }

    fun showLetters() {
        lettersShown = true
        rebuildKeys(letterRows())
    }

    fun showSymbols() {
        lettersShown = false
        rebuildKeys(symbolRows())
    }

    /** Returns true when the back press was consumed inside the keyboard. */
    fun handleBack(): Boolean {
        if (!lettersShown) {
            showLetters()
            return true
        }
        return false
    }

    // --------------------------------------------------------------- layout

    private fun rebuildKeys(rows: List<List<KeySpec>>) {
        keysContainer.removeAllViews()
        rows.forEachIndexed { index, specs ->
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER
            }
            val rowParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                if (index > 0) topMargin = dp(4f)
            }
            keysContainer.addView(row, rowParams)

            specs.forEach { spec ->
                val key = makeKey(
                    context,
                    spec.label,
                    sizeSp = spec.sizeSp,
                    normalColor = when (spec.style) {
                        KeyStyle.NORMAL -> Palette.KEY
                        KeyStyle.ALT -> Palette.KEY_ALT
                        KeyStyle.ACCENT -> Palette.ACCENT
                        KeyStyle.GHOST -> 0x00000000
                    },
                    pressedColor = when (spec.style) {
                        KeyStyle.NORMAL -> Palette.KEY_PRESSED
                        KeyStyle.ALT -> Palette.KEY_PRESSED
                        KeyStyle.ACCENT -> 0xFF8DEAF3.toInt()
                        KeyStyle.GHOST -> 0x00000000
                    },
                    textColor = if (spec.style == KeyStyle.ACCENT) Palette.INK else Palette.TEXT,
                )
                if (spec.style != KeyStyle.GHOST) {
                    key.addPressScale()
                    key.setOnClickListener {
                        haptic()
                        spec.action()
                    }
                } else {
                    key.isClickable = false
                }
                row.addView(
                    key,
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, spec.weight).apply {
                        marginStart = dp(2f)
                        marginEnd = dp(2f)
                    },
                )
            }
        }
    }

    private fun letterRows(): List<List<KeySpec>> {
        val top = "qwertyuiop".map { letterKey(it) }
        val middle = "asdfghjkl".map { letterKey(it) }
        val bottomLetters = "zxcvbnm".map { letterKey(it) }

        val middleRow = ArrayList<KeySpec>(11).apply {
            add(KeySpec("", 0.45f, KeyStyle.GHOST) {})
            addAll(middle)
            add(KeySpec("", 0.45f, KeyStyle.GHOST) {})
        }

        val shift = KeySpec(
            if (shifted) "⇪" else "⇧",
            1.3f,
            if (shifted) KeyStyle.ACCENT else KeyStyle.ALT,
            20f,
        ) {
            shifted = !shifted
            showLetters()
        }

        val bottom = listOf(
            KeySpec(if (chinese) "中/EN" else "EN/中", 1.35f, KeyStyle.ALT, 13f) {
                listener.onToggleLanguage()
            },
            KeySpec("符", 0.9f, KeyStyle.ALT, 16f) { showSymbols() },
            KeySpec(",", 0.8f) { listener.onChar(",") },
            KeySpec("空格", 4.3f, KeyStyle.NORMAL, 15f) { listener.onSpace() },
            KeySpec(".", 0.8f) { listener.onChar(".") },
            KeySpec("↵", 1.35f, KeyStyle.ACCENT, 21f) { listener.onEnter() },
        )

        return listOf(
            top,
            middleRow,
            listOf(shift) + bottomLetters + KeySpec("⌫", 1.3f, KeyStyle.ALT, 19f) {
                listener.onBackspace()
            },
            bottom,
        )
    }

    private fun symbolRows(): List<List<KeySpec>> {
        val digits = "1234567890".map { KeySpec(it.toString(), 1f, KeyStyle.NORMAL, 19f) {
            listener.onChar(it.toString())
        } }
        val symbols = "@ # $ % & * - + ( )".split(' ').map {
            KeySpec(it, 1f, KeyStyle.NORMAL, 18f) { listener.onChar(it) }
        }
        val more = listOf("/", ":", ";", ",", "?", "!", "'", "\"").map {
            KeySpec(it, 1f, KeyStyle.NORMAL, 18f) { listener.onChar(it) }
        }
        val row3 = ArrayList<KeySpec>().apply {
            add(KeySpec("ABC", 1.35f, KeyStyle.ALT, 13f) { showLetters() })
            addAll(more)
            add(KeySpec("⌫", 1.35f, KeyStyle.ALT, 19f) { listener.onBackspace() })
        }
        val bottom = listOf(
            KeySpec(if (chinese) "中/EN" else "EN/中", 1.35f, KeyStyle.ALT, 13f) {
                listener.onToggleLanguage()
            },
            KeySpec("，", 0.9f, KeyStyle.NORMAL, 19f) { listener.onChar(",") },
            KeySpec("空格", 4.1f, KeyStyle.NORMAL, 15f) { listener.onSpace() },
            KeySpec("。", 0.9f, KeyStyle.NORMAL, 19f) { listener.onChar(".") },
            KeySpec("↵", 1.35f, KeyStyle.ACCENT, 21f) { listener.onEnter() },
        )
        return listOf(digits, symbols, row3, bottom)
    }

    private fun letterKey(letter: Char): KeySpec {
        val shown = if (shifted) letter.uppercaseChar().toString() else letter.toString()
        return KeySpec(shown, 1f, KeyStyle.NORMAL, 19f) {
            listener.onChar(shown)
            if (shifted) {
                shifted = false
                showLetters()
            }
        }
    }

    // ------------------------------------------------------------- rendering

    private fun renderCandidates() {
        candidateStrip.removeAllViews()
        composingText.text = composing
        composingText.visibility = if (composing.isEmpty()) View.GONE else View.VISIBLE

        if (composing.isEmpty()) {
            val hint = makeText(
                context,
                if (chinese) "拼音输入 · 点“网页”切换浏览器" else "English · tap 网页 for browser",
                12f,
                Palette.MUTED,
            ).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(7f), 0, dp(7f), 0)
            }
            candidateStrip.addView(
                hint,
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT),
            )
        } else {
            val visible = candidates.take(16)
            if (visible.isEmpty()) {
                val empty = makeText(context, "无候选", 12f, Palette.MUTED)
                empty.setPadding(dp(7f), 0, dp(7f), 0)
                candidateStrip.addView(
                    empty,
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT),
                )
            } else {
                visible.forEachIndexed { index, candidate ->
                    val first = index == 0
                    val label = if (index < 9) "${index + 1} $candidate" else candidate
                    val item = makeText(
                        context,
                        label,
                        if (first) 17f else 16f,
                        if (first) Palette.INK else Palette.TEXT,
                        bold = first,
                    ).apply {
                        gravity = Gravity.CENTER
                        background = rippleDrawable(
                            if (first) Palette.ACCENT else 0x00000000,
                            if (first) 0xFF8DEAF3.toInt() else 0x334DD0E1,
                            7f,
                        )
                        isClickable = true
                        isFocusable = false
                        setPadding(dp(10f), 0, dp(10f), 0)
                        setOnClickListener {
                            haptic()
                            listener.onCandidate(index)
                        }
                    }
                    candidateStrip.addView(
                        item,
                        LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT).apply {
                            marginEnd = dp(2f)
                        },
                    )
                }
            }
        }
        candidateScroll.post { candidateScroll.scrollTo(0, 0) }
    }

    private fun haptic() {
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
}
