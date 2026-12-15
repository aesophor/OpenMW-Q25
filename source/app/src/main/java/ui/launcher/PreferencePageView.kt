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

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.preference.EditTextPreference
import android.preference.ListPreference
import android.preference.Preference
import android.preference.PreferenceCategory
import android.preference.PreferenceGroup
import android.preference.TwoStatePreference
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import com.libopenmw.openmw.R
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Shows a launcher settings screen in the CubeEvil4 menu style. The preferences
 * from the XML stay the model (keys, stored values, dependencies and dialogs are
 * unchanged); only their presentation is new:
 *
 * - a category becomes a gold section heading,
 * - the settings of a group become rows of one rounded card: the name on top,
 *   the value below, both left-aligned,
 *   - a switch has a switch at the right, as on the IB2 launcher,
 *   - a short choice list has its choices side by side as pills at the right;
 *     a longer one has a dropdown at the right that opens the list,
 *   - a [SliderSpec] key has a slider and its value at the right,
 *   - a value (folder, resolution, text) opens its dialog,
 * - each row's explanation sits under its name, as on the IB2 launcher,
 * - entries that open another screen become rows with a chevron, in one card.
 *
 * On a controller the D-pad moves between cells, A changes or opens a cell, and
 * L1/R1 (Q/E on a keyboard) step a value back and forth.
 *
 * Call [refresh] after a preference changed; the controls update in place, so
 * the controller focus stays where it is.
 */
class PreferencePageView(
    context: Context,
    private val screen: PreferenceGroup,
    private val sliders: Map<String, SliderSpec> = emptyMap(),
    private val navigationKeys: Set<String> = emptySet(),
    /** An explanation for a value cell, by preference key. */
    private val notes: Map<String, CharSequence> = emptyMap()
) : FrameLayout(context) {

    /** An inline slider for a preference stored as a decimal string ("" = automatic). */
    class SliderSpec(
        val minimum: Float,
        val maximum: Float,
        val step: Float,
        val defaultValue: Float,
        /** Decimal places stored and shown; 0 stores whole numbers ("4", not "4.0"). */
        val decimals: Int = 1,
        /** When set, the first slider position stores "" and the value shows this text. */
        val autoLabel: (() -> String)? = null,
        /** Show the preference's summary (its explanation) below the grid. */
        val summaryAsNote: Boolean = false
    )

    private val updaters = ArrayList<() -> Unit>()
    private fun dp(value: Int) = LauncherStyle.dp(context, value)

    init {
        background = LauncherStyle.panelBackground()
        // PreferenceFragment binds its adapter to android.R.id.list; keep one, hidden.
        addView(ListView(context).apply {
            id = android.R.id.list
            visibility = View.GONE
        }, LayoutParams(0, 0))

        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(2), dp(22), dp(16))
        }
        buildGroup(body, screen)
        addView(ScrollView(context).apply {
            isFillViewport = true
            addView(body, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        refresh()
    }

    fun refresh() {
        updaters.forEach { it() }
    }

    private fun children(group: PreferenceGroup): List<Preference> =
        (0 until group.preferenceCount).map { group.getPreference(it) }

    /** A row of the page: a label at the left, its settings below each other at the right. */
    private inner class Group(val label: CharSequence?) {
        val cells = ArrayList<View>()
    }

    private fun buildGroup(parent: LinearLayout, group: PreferenceGroup) {
        var current: Group? = null
        val pendingTiles = ArrayList<Preference>()

        fun fullWidth() = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )

        // Screens that only open other screens (the game settings areas): one card of rows.
        fun flushTiles() {
            if (pendingTiles.isEmpty())
                return
            val grid = LauncherStyle.card(context)
            pendingTiles.forEach { LauncherStyle.addRow(grid, navigationTile(it)) }
            parent.addView(grid, fullWidth().apply {
                topMargin = dp(4)
                bottomMargin = dp(4)
            })
            pendingTiles.clear()
        }

        fun flushGroup() {
            val done = current ?: return
            current = null
            if (done.cells.isNotEmpty())
                parent.addView(groupRow(done), fullWidth().apply { topMargin = dp(4) })
        }

        for (preference in children(group)) {
            if (preference is PreferenceCategory) {
                flushGroup()
                flushTiles()
                parent.addView(LauncherStyle.sectionLabel(context, preference.title ?: ""))
                buildGroup(parent, preference)
                continue
            }

            val label = GROUPS[preference.key]
            if (preference.key in navigationKeys && label == null && current?.label == null) {
                flushGroup()
                pendingTiles += preference
                continue
            }
            flushTiles()
            if (label != null || current == null) {
                flushGroup()
                current = Group(label?.let { context.getString(it) })
            }
            val row = current!!
            if (preference.key in navigationKeys) {
                row.cells += navigationTile(preference)
                continue
            }
            val cell = when {
                preference.key in sliders -> sliderCell(preference, sliders.getValue(preference.key))
                preference is TwoStatePreference -> toggleCell(preference)
                preference is ListPreference && (preference.entries?.size ?: 0) >= 2 ->
                    if (fitsAsPills(preference.entries)) pillCell(preference) else choiceCell(preference)
                else -> valueCell(preference)
            }
            row.cells += cell
        }
        flushGroup()
        flushTiles()
    }

    /**
     * The label column at the left and the settings at the right, as in the
     * CubeEvil4 menu; on narrow screens the label goes above the settings.
     */
    private fun groupRow(group: Group): View {
        val wide = context.resources.configuration.screenWidthDp >= 600
        val card = LauncherStyle.card(context)
        group.cells.forEach { LauncherStyle.addRow(card, it) }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        val label = LauncherStyle.text(context, group.label ?: "", 14f, true, LauncherStyle.MUTED).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        return LinearLayout(context).apply {
            setPadding(0, dp(6), 0, dp(6))
            if (wide) {
                orientation = LinearLayout.HORIZONTAL
                // The label sits level with the first setting.
                addView(label, LinearLayout.LayoutParams(dp(LABEL_WIDTH), dp(LauncherStyle.CONTROL_HEIGHT)).apply {
                    marginEnd = dp(16)
                })
                label.gravity = Gravity.CENTER_VERTICAL
                addView(column, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            } else {
                orientation = LinearLayout.VERTICAL
                if (!group.label.isNullOrEmpty())
                    addView(label, LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        bottomMargin = dp(6)
                        marginStart = dp(6)
                    })
                addView(column, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ))
            }
        }
    }

    /**
     * One row of a card: the setting's name on top, its explanation and its value
     * below, all left-aligned; a switch, pills, a dropdown or a slider can take the
     * value's place at the right.
     */
    private inner class Cell(title: CharSequence) {
        val titleView: TextView = LauncherStyle.text(context, title, 16f, true).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        /** The setting's explanation under its name, as on the IB2 launcher; hidden when it has none. */
        val subtitleView: TextView = LauncherStyle.text(context, "", 13f, false).apply {
            setPadding(0, dp(2), 0, 0)
            setLineSpacing(0f, 1.05f)
            visibility = View.GONE
        }
        val valueView: TextView = LauncherStyle.text(context, "", 13.5f, true).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(2), 0, 0)
        }
        val center = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setPadding(dp(18), dp(11), dp(8), dp(11))
            addView(titleView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(subtitleView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(valueView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }

        /** Called by a tap on the row or the A button (rows without their own control). */
        var onActivate: () -> Unit = {}
        /** The preference the cell belongs to; nothing changes while it is disabled. */
        var preference: Preference? = null
        /** When set, this control takes the taps and the focus instead of the whole row. */
        var focusTarget: View? = null

        val root: LinearLayout = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(LauncherStyle.CONTROL_HEIGHT)
            background = LauncherStyle.rowBackground(context)
            isClickable = true
            isFocusable = true
            setOnClickListener { if (enabled()) changed(onActivate) }
        }

        init {
            root.addView(center, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }

        private fun enabled() = preference?.isEnabled != false

        /** Puts [control] (a switch, the pills) at the right instead of the value line. */
        fun setControl(control: View) {
            center.removeView(valueView)
            titleView.maxLines = 2
            root.addView(control, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(14) })
        }

        /**
         * Runs [change] and then redraws the page. A switch stores its value
         * (which already redraws through the settings listener) before Android
         * updates the settings depending on it, so without this redraw those
         * would show the previous state.
         */
        private fun changed(change: () -> Unit) {
            change()
            refresh()
        }

        fun resetColors() {
            titleView.setTextColor(LauncherStyle.INK)
            valueView.setTextColor(LauncherStyle.MUTED)
        }
    }

    /** Shows [explanation] under the name of [cell]; nothing goes below the card any more. */
    private fun note(cell: Cell, explanation: CharSequence?) {
        if (!explanation.isNullOrBlank()) {
            cell.subtitleView.text = explanation
            cell.subtitleView.visibility = View.VISIBLE
        }
    }

    /**
     * L1/R1 (Q/E on a keyboard) and D-pad left/right on [view] step the value of
     * [preference]. Taking left/right here also keeps the focus in the row: the
     * control sits at the right, so left would otherwise jump to "‹ Back".
     */
    private fun stepWithShoulderKeys(view: View, preference: Preference, step: (Int) -> Unit) {
        view.setOnKeyListener { _, keyCode, event ->
            val by = when (keyCode) {
                KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Q, KeyEvent.KEYCODE_DPAD_LEFT -> -1
                KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_DPAD_RIGHT -> 1
                else -> 0
            }
            if (by != 0 && event.action == KeyEvent.ACTION_DOWN && preference.isEnabled) {
                step(by)
                refresh()
            }
            by != 0
        }
    }

    private fun bindEnabled(cell: Cell, preference: Preference) {
        cell.preference = preference
        updaters += {
            val enabled = preference.isEnabled
            cell.root.alpha = if (enabled) 1f else 0.4f
            val target = cell.focusTarget
            if (target != null) {
                // Only the control (a dropdown) takes the taps and the focus.
                cell.root.isFocusable = false
                target.isEnabled = enabled
                target.isFocusable = enabled
            } else {
                cell.root.isEnabled = enabled
                cell.root.isFocusable = enabled
            }
        }
    }

    private fun toggleCell(preference: TwoStatePreference): View {
        val cell = Cell(preference.title ?: "")
        // A switch at the right, as on the IB2 launcher. Only the switch takes taps
        // and the D-pad focus; the rest of the row does nothing. A flips it; L1/R1
        // and D-pad left/right turn it off/on.
        val switch = android.widget.Switch(context).apply {
            isClickable = true
            isFocusable = true
            thumbTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(LauncherStyle.GOLD, SWITCH_THUMB_OFF))
            trackTintList = ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(SWITCH_TRACK_ON, SWITCH_TRACK_OFF))
            setOnCheckedChangeListener { _, on ->
                if (on != preference.isChecked && preference.isEnabled) {
                    preference.isChecked = on
                    refresh()
                }
            }
            stepWithShoulderKeys(this, preference) { by -> preference.isChecked = by > 0 }
        }
        cell.setControl(switch)
        cell.focusTarget = switch
        cell.root.background = null
        cell.root.isClickable = false
        updaters += {
            switch.isChecked = preference.isChecked
            switch.isEnabled = preference.isEnabled
            cell.resetColors()
        }
        bindEnabled(cell, preference)
        note(cell, preference.summary)
        return cell.root
    }


    /** Whether the choices of [entries] fit side by side as pills at the right of a row. */
    private fun fitsAsPills(entries: Array<CharSequence>): Boolean {
        if (entries.size !in 2..4)
            return false
        val paint = android.text.TextPaint().apply {
            textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, PILL_TEXT_SP,
                context.resources.displayMetrics)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val width = entries.sumOf { (paint.measureText(it.toString()) + dp(PILL_PADDING * 2)).toDouble() } + dp(6)
        val screen = context.resources.configuration.screenWidthDp
        val card = screen - 44 - (if (screen >= 600) LABEL_WIDTH + 16 else 0)
        return width <= dp((card * 0.6f).roundToInt())
    }

    /** The choices side by side as pills, the chosen one gold, as on the IB2 launcher. */
    private fun pillCell(preference: ListPreference): View {
        val values = preference.entryValues
        val entries = preference.entries
        val count = values.size
        val cell = Cell(preference.title ?: "")
        fun index() = preference.findIndexOfValue(preference.value).coerceAtLeast(0)
        fun step(by: Int) {
            preference.value = values[((index() + by) % count + count) % count].toString()
        }
        // As on the IB2 launcher, only the pills take taps; the rest of the row does
        // nothing. On a controller the pill group takes the focus: A steps to the
        // next choice, L1/R1 step back and forth.
        val group = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            background = LauncherStyle.background(context, PILL_TRACK, LauncherStyle.BORDER, radius = 10)
            setPadding(dp(3), dp(3), dp(3), dp(3))
            isFocusable = true
            isClickable = true
            setOnClickListener { if (preference.isEnabled) { step(1); refresh() } }
            stepWithShoulderKeys(this, preference) { by -> step(by) }
        }
        val pills = entries.mapIndexed { i, label ->
            LauncherStyle.text(context, label, PILL_TEXT_SP, false).apply {
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(dp(PILL_PADDING), dp(7), dp(PILL_PADDING), dp(7))
                // Tappable; the focus stays on the pill group.
                isClickable = true
                isFocusable = false
                setOnClickListener {
                    if (preference.isEnabled) {
                        preference.value = values[i].toString()
                        refresh()
                    }
                }
                group.addView(this)
            }
        }
        cell.setControl(group)
        cell.focusTarget = group
        cell.root.background = null
        cell.root.isClickable = false
        // Each pill's two looks are made once, so a redraw doesn't cut its press ripple.
        val chosenLook = pills.map { LauncherStyle.shape(context, LauncherStyle.GOLD, 0, radius = 8, strokeWidth = 0) }
        val plainLook = pills.map {
            LauncherStyle.pressable(context, LauncherStyle.shape(context, 0, 0, radius = 8, strokeWidth = 0), radius = 8)
        }
        updaters += {
            val current = index()
            pills.forEachIndexed { i, pill ->
                val on = i == current
                pill.setTextColor(if (on) LauncherStyle.ON_GOLD else LauncherStyle.MUTED)
                val look = if (on) chosenLook[i] else plainLook[i]
                if (pill.background !== look)
                    pill.background = look
            }
            cell.resetColors()
        }
        bindEnabled(cell, preference)
        note(cell, descriptiveSummary(preference))
        return cell.root
    }

    private fun choiceCell(preference: ListPreference): View {
        val values = preference.entryValues
        val count = values.size
        val cell = Cell(preference.title ?: "")
        fun index() = preference.findIndexOfValue(preference.value).coerceAtLeast(0)
        fun step(by: Int) {
            preference.value = values[((index() + by) % count + count) % count].toString()
        }
        // A dropdown at the right, as on the IB2 launcher. Only the dropdown takes
        // taps and the D-pad focus; the rest of the row does nothing.
        // The chosen entry in full, then the ▾, which always shows; a long name on
        // the left gets the room taken from it instead.
        val dropdownValue = LauncherStyle.text(context, "", 14f, true).apply {
            maxLines = 1
            maxWidth = dp(240)
            ellipsize = TextUtils.TruncateAt.END
        }
        val dropdown = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(8), dp(12), dp(8))
            addView(dropdownValue)
            addView(LauncherStyle.text(context, "\u25BE", 14f, true), LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(8) })
            background = LauncherStyle.background(context, PILL_TRACK, LauncherStyle.BORDER, radius = 10)
            isClickable = true
            isFocusable = true
            setOnClickListener { if (preference.isEnabled) openValue(preference) }
            stepWithShoulderKeys(this, preference) { by -> step(by) }
        }
        cell.setControl(dropdown)
        cell.focusTarget = dropdown
        cell.root.background = null
        cell.root.isClickable = false

        updaters += {
            dropdownValue.text = preference.entry ?: ""
            cell.resetColors()
        }
        bindEnabled(cell, preference)
        note(cell, descriptiveSummary(preference))
        return cell.root
    }

    /** A list summary that explains the setting instead of repeating the chosen entry. */
    private fun descriptiveSummary(preference: ListPreference): CharSequence? {
        val summary = preference.summary?.toString() ?: return null
        if (summary.isBlank() || summary == preference.entry?.toString())
            return null
        return summary
    }

    private fun valueCell(preference: Preference): View {
        val cell = Cell(preference.title ?: "")
        cell.valueView.ellipsize = TextUtils.TruncateAt.MIDDLE
        cell.onActivate = { openValue(preference) }
        updaters += {
            val value = when (preference) {
                is ListPreference -> preference.entry
                is EditTextPreference -> preference.text
                else -> preference.summary
            }
            cell.valueView.text = if (value.isNullOrBlank()) "…  ›" else "$value  ›"
            cell.resetColors()
        }
        bindEnabled(cell, preference)
        note(cell, notes[preference.key])
        return cell.root
    }

    private fun navigationTile(preference: Preference): View {
        val tile = LauncherStyle.tile(context, preference.title ?: "", preference.summary ?: "") { openValue(preference) }
        updaters += {
            val enabled = preference.isEnabled
            tile.alpha = if (enabled) 1f else 0.4f
            tile.isEnabled = enabled
            tile.isFocusable = enabled
        }
        return tile
    }

    /** What a tap on the preference did before: its own click handler, or a choice/text dialog. */
    private fun openValue(preference: Preference) {
        if (preference.onPreferenceClickListener?.onPreferenceClick(preference) == true)
            return
        when (preference) {
            is ListPreference -> AlertDialog.Builder(context)
                .setTitle(preference.dialogTitle ?: preference.title)
                .setSingleChoiceItems(preference.entries, preference.findIndexOfValue(preference.value)) { dialog, which ->
                    preference.value = preference.entryValues[which].toString()
                    refresh()
                    dialog.dismiss()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
            is EditTextPreference -> {
                val input = EditText(context).apply {
                    setText(preference.text)
                    setSingleLine(true)
                    setSelection(text.length)
                }
                val frame = FrameLayout(context).apply {
                    setPadding(dp(20), dp(8), dp(20), 0)
                    addView(input)
                }
                AlertDialog.Builder(context)
                    .setTitle(preference.dialogTitle ?: preference.title)
                    .setView(frame)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(android.R.string.ok) { _, _ -> preference.text = input.text.toString() }
                    .show()
            }
        }
    }

    private fun sliderCell(preference: Preference, spec: SliderSpec): View {
        val prefs = preference.sharedPreferences
        val key = preference.key
        // With an automatic value, the first slider position is "Auto".
        val autoOffset = if (spec.autoLabel != null) 1 else 0
        val steps = ((spec.maximum - spec.minimum) / spec.step).roundToInt() + autoOffset

        fun valueFor(position: Int) =
            (spec.minimum + (position - autoOffset) * spec.step).coerceIn(spec.minimum, spec.maximum)
        fun format(value: Float) =
            if (spec.decimals == 0) value.roundToInt().toString()
            else String.format(Locale.ROOT, "%.${spec.decimals}f", value)
        fun label(position: Int) =
            if (position < autoOffset) spec.autoLabel?.invoke().orEmpty() else format(valueFor(position))
        fun store(position: Int) =
            prefs.edit().putString(key, if (position < autoOffset) "" else format(valueFor(position))).apply()
        fun position(): Int {
            val value = prefs.getString(key, "").orEmpty().toFloatOrNull()
                ?: return if (autoOffset == 1) 0
                    else ((spec.defaultValue.coerceIn(spec.minimum, spec.maximum) - spec.minimum) / spec.step).roundToInt()
            return ((value.coerceIn(spec.minimum, spec.maximum) - spec.minimum) / spec.step).roundToInt() + autoOffset
        }

        val cell = Cell(preference.title ?: "")
        val seekBar = SeekBar(context).apply {
            max = steps
            // As on the IB2 launcher, only the slider takes touches and the focus;
            // the rest of the row does nothing.
            isFocusable = true
            setPadding(dp(8), 0, dp(8), 0)
            progressTintList = ColorStateList.valueOf(LauncherStyle.GOLD)
            thumbTintList = ColorStateList.valueOf(LauncherStyle.GOLD)
            progressBackgroundTintList = ColorStateList.valueOf(LauncherStyle.BORDER)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                    if (fromUser)
                        cell.valueView.text = label(progress)
                }
                override fun onStartTrackingTouch(bar: SeekBar) = Unit
                override fun onStopTrackingTouch(bar: SeekBar) {
                    store(bar.progress)
                    refresh()
                }
            })
        }
        // As on the IB2 launcher: name and explanation at the left, then the slider
        // and the value in white at the right. L1/R1 step it on a controller.
        cell.center.removeView(cell.valueView)
        cell.valueView.setPadding(0, 0, 0, 0)
        cell.valueView.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        cell.valueView.textSize = 14f
        cell.valueView.minWidth = dp(SLIDER_VALUE_WIDTH)
        cell.valueView.maxWidth = dp(140)
        cell.root.addView(seekBar, LinearLayout.LayoutParams(dp(SLIDER_WIDTH), dp(32)))
        cell.root.addView(cell.valueView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(18) })
        // D-pad left/right, L1/R1 and -/+ move the focused slider one step and store
        // it. -/+ are taken here too: SeekBar would move them without storing.
        seekBar.setOnKeyListener { _, keyCode, event ->
            val by = when (keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_Q,
                KeyEvent.KEYCODE_MINUS, KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> -1
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_E,
                KeyEvent.KEYCODE_PLUS, KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_NUMPAD_ADD -> 1
                else -> 0
            }
            if (by != 0 && event.action == KeyEvent.ACTION_DOWN && preference.isEnabled) {
                store((position() + by).coerceIn(0, steps))
                refresh()
            }
            by != 0
        }
        cell.focusTarget = seekBar
        // The slider and its value take the right side; a long name gets a second line.
        cell.titleView.maxLines = 2
        cell.root.background = null
        cell.root.isClickable = false

        updaters += {
            val current = position().coerceIn(0, steps)
            seekBar.progress = current
            seekBar.isEnabled = preference.isEnabled
            cell.valueView.text = label(current)
            cell.resetColors()
            cell.valueView.setTextColor(LauncherStyle.INK)
        }
        bindEnabled(cell, preference)
        note(cell, if (spec.summaryAsNote) preference.summary else null)
        return cell.root
    }

    private companion object {
        const val LABEL_WIDTH = 190
        // The IB2 launcher's switch and choice pills.
        const val SWITCH_THUMB_OFF = 0xffB8BCC6.toInt()
        const val SWITCH_TRACK_ON = 0x80E2B155.toInt()
        const val SWITCH_TRACK_OFF = 0xff3A3F4C.toInt()
        const val PILL_TRACK = 0xff11131A.toInt()
        const val PILL_TEXT_SP = 14f
        const val PILL_PADDING = 14
        const val SLIDER_WIDTH = 190
        const val SLIDER_VALUE_WIDTH = 52

        /**
         * The label in the left column, by the key of the first setting it covers;
         * it covers the following settings up to the next label or section.
         */
        val GROUPS: Map<String, Int> = mapOf(
            // Game settings > Gameplay
            "gs_soulgem_values_rebalance" to R.string.launcher_group_balance,
            "gs_toggle_sneak" to R.string.launcher_group_movement,
            "gs_uncapped_damage_fatigue" to R.string.launcher_group_combat,
            "gs_followers_defend_immediately" to R.string.launcher_group_followers,
            "gs_permanent_barter_disposition_changes" to R.string.launcher_group_merchants,
            "gs_npc_avoid_collision" to R.string.launcher_group_npcs,
            "gs_racial_variation_in_speed_fix" to R.string.launcher_group_gameplay,
            "gs_maximum_quicksaves" to R.string.launcher_group_quicksave,
            // Game settings > Graphics
            "gs_object_paging_min_size" to R.string.launcher_group_paging,
            "pref_physicsFPS2" to R.string.launcher_group_physics,
            "gs_auto_use_object_normal_maps" to R.string.launcher_group_shader_options,
            "gs_radial_fog" to R.string.launcher_group_fog,
            "gs_soft_particles" to R.string.launcher_group_processing,
            // Game settings > Shadows
            "gs_enable_shadows" to R.string.launcher_group_shadows,
            "gs_player_shadows" to R.string.launcher_group_shadow_types,
            "gs_shadow_quality" to R.string.launcher_group_shadow_options,
            // Game settings > Animations
            "gs_use_magic_item_animation" to R.string.launcher_group_animation_types,
            "gs_smooth_movement" to R.string.launcher_group_transitions,
            // Game settings > Interface
            "pref_truetype_fonts" to R.string.launcher_group_font,
            "gs_show_owned" to R.string.launcher_group_owned,
            "gs_show_effect_duration" to R.string.launcher_group_info,
            "gs_change_dialogue_topic_color" to R.string.launcher_group_design,
            "gs_can_zoom_on_maps" to R.string.launcher_group_zoom,
            // Game settings > Engine
            "gs_groundcover_enabled" to R.string.launcher_group_groundcover,
            "gs_build_navmesh" to R.string.launcher_group_meshes,
            "gs_navmesh_threads" to R.string.launcher_group_threads,
            // Game settings > Advanced
            "pref_user_data_dir" to R.string.launcher_group_saves,
            "pref_encoding" to R.string.launcher_group_language,
            "pref_cheats_enabled" to R.string.launcher_group_cheats,
            "pref_skip_gui" to R.string.launcher_group_start,
            // Graphics & performance
            "gs_framerate_limit" to R.string.launcher_group_framerate,
            "pref_customResolution" to R.string.launcher_group_resolution,
            "pref_display_cutout_area" to R.string.launcher_group_display,
            "pref_shadersDir_v2" to R.string.launcher_group_shader,
            // Controls
            "pref_uiScaling" to R.string.launcher_group_interface,
            "pref_omw051_controller_trigger_thresholds" to R.string.launcher_group_controls,
            "pref_controls" to R.string.launcher_group_onscreen,
            // Audio
            "pref_omw050_doppler" to R.string.launcher_group_sound
        )
    }
}
