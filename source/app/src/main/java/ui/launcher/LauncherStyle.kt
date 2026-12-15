/*
    This file is part of OpenMW-Android.

    OpenMW-Android is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    OpenMW-Android is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with OpenMW-Android.  If not, see <https://www.gnu.org/licenses/>.
*/

package ui.launcher

import android.content.Context
import android.graphics.Typeface
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The launcher's look, laid out like the CubeEvil4 in-game menu, in the colours
 * of the Infinity Blade port's launcher: blue-black panels on a diagonal
 * gradient, near-white text, an amber gold for the selection and the main action.
 * Items sit left-aligned in rows, grouped into rounded cards with thin lines
 * between the rows, as on the Infinity Blade launcher's pages.
 */
object LauncherStyle {
    const val PANEL = 0xff0E1017.toInt()
    const val SURFACE = 0xff1A1D27.toInt()
    const val BORDER = 0xff2B303D.toInt()
    const val INK = 0xffF2F2F5.toInt()
    const val MUTED = 0xff9AA0AE.toInt()
    const val GOLD = 0xffE2B155.toInt()
    // Rows in a card: the line between them and the chevron.
    const val DIVIDER = 0xff262A35.toInt()
    const val FAINT = 0xff6B7180.toInt()
    const val CARD_FILL = 0xf01A1D27.toInt()
    const val CARD_RADIUS = 18
    // The Play button: amber fill and dark text.
    const val ON_GOLD = 0xff1E1606.toInt()
    const val PRIMARY_RADIUS = 12
    const val PLAY_TEXT_SP = 17f
    const val PLAY_MARK_SCALE = 0.7f
    const val BACK_TEXT_SP = 18f
    // The page background: a diagonal gradient from the top left.
    const val BG_TOP = 0xff161924.toInt()
    const val BG_BOTTOM = 0xff07080C.toInt()

    fun panelBackground(): Drawable =
        GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(BG_TOP, BG_BOTTOM))

    // The update button's colours, as in CubeEvil4.
    const val UPDATE_GREEN = 0xff2d5233.toInt()
    const val UPDATE_GREEN_EDGE = 0xff4f8a57.toInt()
    const val UPDATE_RED = 0xff7a2a26.toInt()
    const val UPDATE_RED_EDGE = 0xffb2463f.toInt()

    // Status tag on the game data card, drawn like the IB2 launcher's tags: a translucent tint, no border.
    const val OK_FILL = 0x29509F64
    const val OK_TEXT = 0xff9FD3A8.toInt()
    const val WARN_FILL = 0x29D2645A
    const val WARN_TEXT = 0xffF0A8A0.toInt()
    const val TAG_RADIUS = 6

    /** Styles [tag] as a small status tag in the IB2 launcher's look. */
    fun tag(context: Context, tag: TextView, fill: Int, ink: Int) {
        tag.setTextColor(ink)
        tag.background = shape(context, fill, 0, TAG_RADIUS, strokeWidth = 0)
    }

    /** Height of every button, tile and setting cell, in dp. */
    const val CONTROL_HEIGHT = 64
    /** Height of the Back and Play buttons in a header row, in dp: the height of the app icon. */
    const val HEADER_BUTTON_HEIGHT = 40
    /** Gap between controls and around rows, in dp. */
    const val GAP = 8
    const val BUTTON_RADIUS = 12

    fun dp(context: Context, value: Int): Int =
        (value * context.resources.displayMetrics.density + 0.5f).toInt()

    fun shape(context: Context, fill: Int, stroke: Int, radius: Int = BUTTON_RADIUS, strokeWidth: Int = 1): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(context, radius).toFloat()
            setStroke(dp(context, strokeWidth), stroke)
        }

    /** A press ripple as in the Infinity Blade port: a soft white wash clipped to the same rounded shape. */
    const val RIPPLE = 0x30ffffff

    fun pressable(context: Context, base: Drawable, radius: Int = BUTTON_RADIUS): Drawable =
        RippleDrawable(ColorStateList.valueOf(RIPPLE), base, shape(context, 0xffffffff.toInt(), 0, radius, strokeWidth = 0))

    /**
     * A background that ripples when pressed. A focused control (D-pad) shows the
     * ripple's soft wash, as on the IB2 launcher; there is no gold frame.
     */
    fun background(context: Context, fill: Int, stroke: Int, radius: Int = BUTTON_RADIUS): Drawable =
        pressable(context, shape(context, fill, stroke, radius), radius)

    fun text(context: Context, label: CharSequence, sizeSp: Float, bold: Boolean, color: Int = if (bold) INK else MUTED): TextView =
        TextView(context).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    /** A section heading as on the Infinity Blade launcher: small gold capitals above a card. */
    fun sectionLabel(context: Context, label: CharSequence): TextView =
        text(context, label.toString().uppercase(), 12.5f, true, GOLD).apply {
            letterSpacing = 0.12f
            setPadding(dp(context, 6), dp(context, 20), 0, dp(context, 8))
        }

    /** A rounded card that groups rows; add the rows with [addRow]. */
    fun card(context: Context): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(context, CARD_FILL, BORDER, CARD_RADIUS)
            clipToOutline = true
        }

    /** Adds [row] to [card], with a thin inset line above it when it is not the first. */
    fun addRow(card: LinearLayout, row: View) {
        val context = card.context
        if (card.childCount > 0)
            card.addView(View(context).apply { setBackgroundColor(DIVIDER) },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 1).apply {
                    marginStart = dp(context, 18)
                    marginEnd = dp(context, 18)
                })
        card.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
    }

    /** The background of a row in a card: no fill, a ripple when pressed or focused. */
    fun rowBackground(context: Context): Drawable =
        background(context, 0, 0, radius = 0)

    /** A row's title with an optional smaller line under it, left-aligned. */
    fun labels(context: Context, title: CharSequence, subtitle: CharSequence?): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(context, title, 16f, true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
            if (!subtitle.isNullOrEmpty())
                addView(text(context, subtitle, 13f, false).apply {
                    maxLines = 3
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(context, 2), 0, 0)
                })
        }

    /** A plain button of the common height. */
    fun button(context: Context, label: CharSequence, primary: Boolean = false, onClick: (View) -> Unit): TextView =
        TextView(context).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            minHeight = dp(context, CONTROL_HEIGHT)
            setPadding(dp(context, 16), 0, dp(context, 16), 0)
            if (primary) {
                // The Play button of the Infinity Blade port: filled amber, dark text, a play mark.
                text = TextUtils.concat(android.text.SpannableString("\u25B6").apply {
                    setSpan(android.text.style.RelativeSizeSpan(PLAY_MARK_SCALE), 0, length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }, "  ", label)
                setTextColor(ON_GOLD)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                letterSpacing = 0.04f
                background = background(context, GOLD, GOLD, PRIMARY_RADIUS)
            } else {
                setTextColor(INK)
                background = background(context, SURFACE, BORDER)
            }
            isClickable = true
            isFocusable = true
            setOnClickListener(onClick)
        }

    /**
     * The frame of a launcher sub-page: "‹ Back" and the title on top, [content]
     * below. Play is only on the home screen.
     */
    fun pageFrame(
        context: Context,
        title: CharSequence,
        onBack: () -> Unit,
        content: View,
        valueHint: Boolean = true
    ): LinearLayout {
        fun d(v: Int) = dp(context, v)
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(d(22), d(12), d(22), d(12))
            val small = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, d(HEADER_BUTTON_HEIGHT))
            // Back a little larger than on the IB2 launcher (16 sp). Play is only on the home screen.
            addView(text(context, context.getString(com.libopenmw.openmw.R.string.launcher_back), BACK_TEXT_SP, false, GOLD).apply {
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                setPadding(d(10), 0, d(12), 0)
                background = background(context, 0, 0, radius = 10)
                isClickable = true
                isFocusable = true
                setOnClickListener { onBack() }
            }, small)
            addView(text(context, title, 22f, true).apply {
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = d(8)
                marginEnd = d(16)
            })
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = panelBackground()
            addView(header, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(content, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        }
    }

    /** A row that opens something: title, a line under it and a chevron, as on the Infinity Blade launcher. */
    fun tile(context: Context, title: CharSequence, summary: CharSequence?, onClick: (View) -> Unit): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 18), dp(context, 13), dp(context, 14), dp(context, 13))
            background = rowBackground(context)
            isClickable = true
            isFocusable = true
            setOnClickListener(onClick)
            addView(labels(context, title, summary), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(text(context, "›", 24f, false, FAINT).apply { setPadding(dp(context, 12), 0, 0, dp(context, 2)) })
        }
}
