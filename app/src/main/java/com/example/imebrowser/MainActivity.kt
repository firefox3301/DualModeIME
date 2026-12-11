package com.example.imebrowser

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Launcher/setup screen plus a real EditText for acceptance testing. */
class MainActivity : Activity() {

    private lateinit var enabledValue: TextView
    private lateinit var selectedValue: TextView
    private lateinit var testInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Palette.INK
        window.navigationBarColor = Palette.INK
        setContentView(buildContent())
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) refreshStatus()
    }

    private fun buildContent(): View {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Palette.LIGHT_BG)
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(22f), dp(20f), dp(30f))
        }
        scroll.addView(
            root,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )

        root.addView(
            makeText(this, "双模输入法", 29f, Palette.LIGHT_TEXT, bold = true).apply {
                letterSpacing = 0.01f
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        root.addView(
            makeText(
                this,
                "一个输入法窗口，两种形态：拼音键盘与网页浏览器。",
                14f,
                Palette.LIGHT_MUTED,
            ).apply {
                setPadding(0, dp(6f), 0, dp(16f))
                setLineSpacing(dp(2f).toFloat(), 1f)
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        root.addView(buildHero(), blockParams(top = 0f))

        root.addView(sectionLabel("当前状态"), blockParams(top = 20f))
        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedDrawable(Palette.LIGHT_SURFACE, 16f, Palette.LIGHT_LINE)
            setPadding(dp(16f), dp(4f), dp(16f), dp(4f))
        }
        enabledValue = statusValue()
        selectedValue = statusValue()
        statusCard.addView(statusRow("输入法服务", enabledValue))
        statusCard.addView(divider())
        statusCard.addView(statusRow("当前输入法", selectedValue))
        root.addView(statusCard, blockParams(top = 8f))

        root.addView(sectionLabel("启用步骤"), blockParams(top = 22f))
        val enableButton = actionButton(
            "1. 启用输入法",
            Palette.ACCENT,
            Palette.INK,
        ) { openImeSettings() }
        val selectButton = actionButton(
            "2. 选择输入法",
            Palette.LIGHT_TEXT,
            Palette.LIGHT_SURFACE,
        ) { showImePicker() }
        val testButton = actionButton(
            "3. 聚焦测试输入框",
            Palette.LIGHT_SURFACE,
            Palette.LIGHT_TEXT,
            outlined = true,
        ) { focusTestInput() }
        root.addView(enableButton, blockParams(top = 8f))
        root.addView(selectButton, blockParams(top = 8f))
        root.addView(testButton, blockParams(top = 8f))

        root.addView(sectionLabel("输入测试"), blockParams(top = 22f))
        testInput = EditText(this).apply {
            hint = getString(R.string.test_hint)
            setHintTextColor(Palette.LIGHT_MUTED)
            setTextColor(Palette.LIGHT_TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
            minLines = 4
            maxLines = 8
            setPadding(dp(14f), dp(12f), dp(14f), dp(12f))
            background = roundedDrawable(Palette.LIGHT_SURFACE, 14f, Palette.LIGHT_LINE)
            contentDescription = "测试输入框"
            setOnFocusChangeListener { _, hasFocus ->
                if (hasFocus) {
                    testInput.postDelayed({
                        (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                            .showSoftInput(testInput, InputMethodManager.SHOW_IMPLICIT)
                    }, 180)
                }
            }
        }
        root.addView(testInput, blockParams(top = 8f, height = 128f))

        root.addView(sectionLabel("使用提示"), blockParams(top = 22f))
        val tips = TextView(this).apply {
            text = getString(R.string.usage_body)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTextColor(0xFF6C5A38.toInt())
            setLineSpacing(dp(3f).toFloat(), 1f)
            setPadding(dp(14f), dp(13f), dp(14f), dp(13f))
            background = roundedDrawable(0xFFFFF8E8.toInt(), 14f, 0xFFF0DFC0.toInt())
        }
        root.addView(tips, blockParams(top = 8f))

        root.addView(
            makeText(
                this,
                "v1.0.0 · 本地拼音词库 · 无账号、无上传",
                11f,
                Palette.DIM,
            ).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(22f), 0, 0)
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        return scroll
    }

    private fun buildHero(): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedDrawable(Palette.INK, 20f)
            setPadding(dp(18f), dp(18f), dp(18f), dp(18f))
        }
        val badge = makeText(this, "KEYBOARD  ⇄  WEB", 11f, Palette.ACCENT, bold = true).apply {
            letterSpacing = 0.12f
        }
        card.addView(badge)
        card.addView(
            makeText(this, "不用离开输入法，直接浏览网页。", 20f, Palette.TEXT, bold = true).apply {
                setPadding(0, dp(10f), 0, dp(6f))
            },
        )
        card.addView(
            makeText(
                this,
                "点击键盘上的“网页”，整个输入法窗口切换为 WebView；网页状态在切回键盘后仍会保留。",
                12.5f,
                Palette.MUTED,
            ).apply {
                setLineSpacing(dp(3f).toFloat(), 1f)
            },
        )
        val chips = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(14f), 0, 0)
        }
        chips.addView(chip("拼音 / 英文"))
        chips.addView(chip("地址栏"))
        chips.addView(chip("网页历史"))
        card.addView(chips)
        return card
    }

    private fun chip(text: String): TextView =
        makeText(this, text, 11f, Palette.WARM, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(9f), dp(5f), dp(9f), dp(5f))
            background = roundedDrawable(0xFF1B2734.toInt(), 7f, 0xFF2A3948.toInt())
            setTextColor(0xFFD9C9A5.toInt())
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            params.marginEnd = dp(6f)
            layoutParams = params
        }

    private fun statusRow(label: String, value: TextView): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(13f), 0, dp(13f))
        }
        row.addView(
            makeText(this, label, 13f, Palette.LIGHT_MUTED),
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        row.addView(
            value,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        return row
    }

    private fun statusValue(): TextView =
        makeText(this, "—", 13f, Palette.LIGHT_MUTED, bold = true).apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
        }

    private fun divider(): View = View(this).apply {
        setBackgroundColor(Palette.LIGHT_LINE)
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(1f),
        )
    }

    private fun sectionLabel(text: String): TextView =
        makeText(this, text, 12f, Palette.LIGHT_MUTED, bold = true).apply {
            letterSpacing = 0.08f
        }

    private fun actionButton(
        label: String,
        background: Int,
        foreground: Int,
        outlined: Boolean = false,
        onClick: () -> Unit,
    ): TextView = makeText(this, label, 15f, foreground, bold = true).apply {
        gravity = Gravity.CENTER
        this.background = if (outlined) {
            rippleDrawable(Palette.LIGHT_SURFACE, 0xFFE8F6F8.toInt(), 13f, Palette.LIGHT_LINE)
        } else {
            rippleDrawable(background, blendPressed(background), 13f)
        }
        isClickable = true
        isFocusable = true
        setPadding(dp(12f), 0, dp(12f), 0)
        addPressScale()
        setOnClickListener {
            performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
            onClick()
        }
    }

    private fun blendPressed(color: Int): Int {
        val r = ((color shr 16 and 0xFF) * 0.86).toInt()
        val g = ((color shr 8 and 0xFF) * 0.86).toInt()
        val b = ((color and 0xFF) * 0.86).toInt()
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun blockParams(top: Float, height: Float = 0f): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            if (height > 0f) dp(height) else LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply {
            topMargin = dp(top)
        }

    private fun refreshStatus() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        val isEnabled = try {
            imm.enabledInputMethodList.any {
                it.packageName == packageName &&
                    it.serviceName == ImeBrowserService::class.java.name
            }
        } catch (_: Throwable) {
            false
        }
        val selected = try {
            Settings.Secure.getString(
                contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD,
            ).orEmpty()
        } catch (_: SecurityException) {
            ""
        }
        val isSelected = selected.contains("ImeBrowserService")

        enabledValue.text = if (isEnabled) "● 已启用" else "○ 未启用"
        enabledValue.setTextColor(if (isEnabled) 0xFF0F8B9B.toInt() else 0xFFB25B4B.toInt())
        selectedValue.text = when {
            isSelected -> "● 已选中"
            selected.isEmpty() -> "○ 请在键盘选择器中确认"
            else -> "○ 未选中"
        }
        selectedValue.setTextColor(
            if (isSelected) 0xFF0F8B9B.toInt() else 0xFFB25B4B.toInt(),
        )
    }

    private fun openImeSettings() {
        try {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        } catch (_: Throwable) {
            Toast.makeText(this, R.string.open_settings_failed, Toast.LENGTH_LONG).show()
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (_: Throwable) {
                // Nothing else to open.
            }
        }
    }

    private fun showImePicker() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showInputMethodPicker()
    }

    private fun focusTestInput() {
        testInput.requestFocus()
        testInput.setSelection(testInput.text.length)
        val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
        testInput.postDelayed({
            imm.showSoftInput(testInput, InputMethodManager.SHOW_IMPLICIT)
        }, 180)
    }

    private fun dp(value: Float): Int = (value * resources.displayMetrics.density + 0.5f).toInt()
}
