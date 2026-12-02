package com.zerointerrupt.piano.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputFilter
import android.view.Gravity
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.zerointerrupt.piano.model.KeyboardMode
import kotlin.math.roundToInt

/**
 * Focusable Material Design 3 overlay dialog allowing users to select keyboard mode (21/36),
 * name & save a calibration profile directly from the overlay.
 */
@SuppressLint("ViewConstructor")
class CalibrationSaveOverlayView(
    context: Context,
    palette: OverlayMd3Palette,
    currentProfileName: String,
    initialKeyboardMode: KeyboardMode,
    subtitle: String,
    private val onSaveOverwrite: (name: String, mode: KeyboardMode) -> Unit,
    private val onSaveAsNew: (name: String, mode: KeyboardMode) -> Unit,
    private val onCancel: () -> Unit
) : FrameLayout(context) {

    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Int = (v * density).roundToInt()

    private val nameInput: EditText
    private var selectedMode: KeyboardMode = initialKeyboardMode

    init {
        setBackgroundColor(Color.argb(130, 0, 0, 0))
        isClickable = true
        isFocusable = true

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20f), dp(18f), dp(20f), dp(16f))
            background = GradientDrawable().apply {
                setColor(palette.surfaceContainerHigh)
                cornerRadius = dp(24f).toFloat()
                setStroke(dp(1f), OverlayMd3Palette.withAlpha(palette.outlineVariant, 175))
            }
            elevation = dp(12f).toFloat()
            isClickable = true
        }

        val titleTv = TextView(context).apply {
            text = "保存校准方案"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(palette.onSurface)
        }

        val subTv = TextView(context).apply {
            text = subtitle
            textSize = 12f
            setTextColor(palette.onSurfaceVariant)
            setPadding(0, dp(4f), 0, dp(10f))
        }

        val rippleAlpha = if (palette.isDark) 84 else 68

        // 21-key / 36-key segmented pill selector
        val modeRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(12f)
            }
        }

        lateinit var mode21Btn: TextView
        lateinit var mode36Btn: TextView

        fun styleModeButtons() {
            val is21 = selectedMode == KeyboardMode.KEYS_21
            mode21Btn.setTextColor(if (is21) palette.onPrimary else palette.onSecondaryContainer)
            mode21Btn.background = OverlayMd3Palette.createRipplePill(
                bgColor = if (is21) palette.primary else palette.secondaryContainer,
                rippleColor = if (is21) palette.onPrimary else palette.onSecondaryContainer,
                radiusPx = dp(999f).toFloat(),
                rippleAlpha = rippleAlpha
            )
            mode36Btn.setTextColor(if (!is21) palette.onPrimary else palette.onSecondaryContainer)
            mode36Btn.background = OverlayMd3Palette.createRipplePill(
                bgColor = if (!is21) palette.primary else palette.secondaryContainer,
                rippleColor = if (!is21) palette.onPrimary else palette.onSecondaryContainer,
                radiusPx = dp(999f).toFloat(),
                rippleAlpha = rippleAlpha
            )
        }

        mode21Btn = TextView(context).apply {
            text = "21 键"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            isClickable = true
            setPadding(dp(12f), dp(9f), dp(12f), dp(9f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(4f)
            }
            setOnClickListener {
                selectedMode = KeyboardMode.KEYS_21
                styleModeButtons()
            }
        }

        mode36Btn = TextView(context).apply {
            text = "36 键"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            isClickable = true
            setPadding(dp(12f), dp(9f), dp(12f), dp(9f))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(4f)
            }
            setOnClickListener {
                selectedMode = KeyboardMode.KEYS_36
                styleModeButtons()
            }
        }
        styleModeButtons()
        modeRow.addView(mode21Btn)
        modeRow.addView(mode36Btn)

        nameInput = EditText(context).apply {
            setText(currentProfileName)
            setSelection(text.length)
            hint = "方案名称"
            textSize = 14.5f
            isSingleLine = true
            filters = arrayOf(InputFilter.LengthFilter(24))
            setTextColor(palette.onSurface)
            setHintTextColor(OverlayMd3Palette.withAlpha(palette.onSurfaceVariant, 160))
            setPadding(dp(14f), dp(10f), dp(14f), dp(10f))
            background = GradientDrawable().apply {
                setColor(palette.surfaceContainerLow)
                cornerRadius = dp(14f).toFloat()
                setStroke(dp(1.2f), palette.primary)
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14f)
            }
        }

        val btnRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val cancelBtn = TextView(context).apply {
            text = "取消"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            isClickable = true
            setTextColor(palette.onSurfaceVariant)
            setPadding(dp(14f), dp(9f), dp(14f), dp(9f))
            background = OverlayMd3Palette.createRipplePill(
                bgColor = Color.TRANSPARENT,
                rippleColor = palette.onSurface,
                radiusPx = dp(999f).toFloat(),
                rippleAlpha = rippleAlpha
            )
            setOnClickListener {
                hideIme()
                onCancel()
            }
        }

        val overwriteBtn = TextView(context).apply {
            text = "覆盖当前"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            isClickable = true
            setTextColor(palette.onSecondaryContainer)
            setPadding(dp(14f), dp(9f), dp(14f), dp(9f))
            background = OverlayMd3Palette.createRipplePill(
                bgColor = palette.secondaryContainer,
                rippleColor = palette.onSecondaryContainer,
                radiusPx = dp(999f).toFloat(),
                rippleAlpha = rippleAlpha
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(8f)
            }
            setOnClickListener {
                hideIme()
                val name = nameInput.text?.toString()?.trim().orEmpty().ifBlank { currentProfileName }
                onSaveOverwrite(name, selectedMode)
            }
        }

        val saveNewBtn = TextView(context).apply {
            text = "另存为新方案"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            isClickable = true
            setTextColor(palette.onPrimary)
            setPadding(dp(16f), dp(9f), dp(16f), dp(9f))
            background = OverlayMd3Palette.createRipplePill(
                bgColor = palette.primary,
                rippleColor = palette.onPrimary,
                radiusPx = dp(999f).toFloat(),
                rippleAlpha = rippleAlpha
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(8f)
            }
            setOnClickListener {
                hideIme()
                val name = nameInput.text?.toString()?.trim().orEmpty().ifBlank { currentProfileName }
                onSaveAsNew(name, selectedMode)
            }
        }

        btnRow.addView(cancelBtn)
        btnRow.addView(overwriteBtn)
        btnRow.addView(saveNewBtn)

        card.addView(titleTv)
        card.addView(subTv)
        card.addView(modeRow)
        card.addView(nameInput)
        card.addView(btnRow)

        val cardLp = LayoutParams(dp(336f), LayoutParams.WRAP_CONTENT, Gravity.CENTER)
        addView(card, cardLp)

        setOnClickListener {
            hideIme()
            onCancel()
        }

        post {
            nameInput.requestFocus()
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(nameInput, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    private fun hideIme() {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(nameInput.windowToken, 0)
    }
}
