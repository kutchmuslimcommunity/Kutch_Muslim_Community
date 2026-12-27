package com.kutchmuslim.enterprise.features.publish

import android.app.AlertDialog
import android.content.Context
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.TextView
import android.view.Gravity
import com.kutchmuslim.enterprise.features.shared.bilingual
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** Explicit three-wheel picker; independent of OEM calendar/DatePicker theme. */
internal fun showPublicationDatePicker(context: Context, deathNotice: Boolean,
                                       initialValue: String, gu: Boolean, onPicked: (String) -> Unit) {
    val now = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata"))
    val todayYear = now.get(Calendar.YEAR)
    val todayMonth = now.get(Calendar.MONTH) + 1
    val todayDay = now.get(Calendar.DAY_OF_MONTH)
    val minYear = if (deathNotice) 1900 else todayYear
    val maxYear = if (deathNotice) todayYear else maxOf(2100, todayYear)
    val initial = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply {
        val format = SimpleDateFormat("dd/MM/yyyy", Locale.US).apply { isLenient = false; timeZone = TimeZone.getTimeZone("Asia/Kolkata") }
        runCatching { format.parse(initialValue) }.getOrNull()?.let { time = it }
    }
    val layout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        val pad = (12 * resources.displayMetrics.density).toInt()
        setPadding(pad, pad, pad, pad)
    }
    fun wheel(label: String, from: Int, to: Int, selected: Int, digits: Int): NumberPicker {
        val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        column.addView(TextView(context).apply { text = label; gravity = Gravity.CENTER })
        val picker = NumberPicker(context).apply {
            minValue = from; maxValue = to
            value = selected.coerceIn(from, to)
            wrapSelectorWheel = false
            descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS
            setFormatter { String.format(Locale.US, "%0${digits}d", it) }
            contentDescription = label
        }
        column.addView(picker, LinearLayout.LayoutParams(-1, -2))
        layout.addView(column, LinearLayout.LayoutParams(0, -2, 1f))
        return picker
    }
    val day = wheel(bilingual(gu, "Day", "દિવસ"), 1, 31, initial.get(Calendar.DAY_OF_MONTH), 2)
    val month = wheel(bilingual(gu, "Month", "મહિનો"), 1, 12, initial.get(Calendar.MONTH) + 1, 2)
    val year = wheel(bilingual(gu, "Year", "વર્ષ"), minYear, maxYear, initial.get(Calendar.YEAR), 4)
    fun setRange(picker: NumberPicker, low: Int, high: Int) {
        val selected = picker.value.coerceIn(low, high)
        // Expand before shrinking to avoid temporarily inconsistent NumberPicker bounds.
        if (low < picker.minValue) picker.minValue = low
        if (high > picker.maxValue) picker.maxValue = high
        picker.minValue = low; picker.maxValue = high
        picker.value = selected; picker.wrapSelectorWheel = false
    }
    fun updateBounds() {
        val monthLow = if (!deathNotice && year.value == todayYear) todayMonth else 1
        val monthHigh = if (deathNotice && year.value == todayYear) todayMonth else 12
        setRange(month, monthLow, monthHigh)
        val days = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).apply { clear(); set(year.value, month.value - 1, 1) }
            .getActualMaximum(Calendar.DAY_OF_MONTH)
        val sameMonth = year.value == todayYear && month.value == todayMonth
        setRange(day, if (!deathNotice && sameMonth) todayDay else 1,
            if (deathNotice && sameMonth) todayDay else days)
    }
    updateBounds()
    month.setOnValueChangedListener { _, _, _ -> updateBounds() }
    year.setOnValueChangedListener { _, _, _ -> updateBounds() }
    val dialog = AlertDialog.Builder(context)
        .setTitle(if (deathNotice) bilingual(gu, "Select death date", "અવસાનની તારીખ પસંદ કરો") else bilingual(gu, "Select event date", "કાર્યક્રમની તારીખ પસંદ કરો"))
        .setView(layout)
        .setNegativeButton(bilingual(gu, "Cancel", "રદ કરો"), null)
        .setPositiveButton(bilingual(gu, "Select", "પસંદ કરો")) { _, _ ->
            onPicked(String.format(Locale.US, "%02d/%02d/%04d", day.value, month.value, year.value))
        }.show()
    val blue = android.graphics.Color.rgb(63, 81, 181)
    dialog.getButton(AlertDialog.BUTTON_POSITIVE).apply {
        setTextColor(android.graphics.Color.WHITE)
        backgroundTintList = android.content.res.ColorStateList.valueOf(blue)
        // Native text buttons can have transparent backgrounds, so supply a filled shape.
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(blue)
            cornerRadius = 13 * context.resources.displayMetrics.density
        }
        minHeight = (48 * context.resources.displayMetrics.density).toInt()
    }
    dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(blue)
}
