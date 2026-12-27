package com.kutchmuslim.enterprise.features.religious

import android.app.AlertDialog
import android.widget.LinearLayout
import android.widget.NumberPicker
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/** Explicit spinner wheels, regardless of device theme or system clock style. */
@Composable
internal fun InstitutionTimePickerUi(
    field: String?, initialMinute: Int, gu: Boolean,
    onPicked: (String, String) -> Unit, onDismiss: () -> Unit
) {
    val context = LocalContext.current
    DisposableEffect(context, field) {
        if (field == null) onDispose { }
        else {
            val safe = initialMinute.coerceIn(0, 1439)
            val hour24 = safe / 60
            fun wheel(min: Int, max: Int, selected: Int, labels: Array<String>, description: String) =
                NumberPicker(context).apply {
                    minValue = min; maxValue = max; displayedValues = labels; value = selected
                    wrapSelectorWheel = max - min > 2
                    descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    contentDescription = description
                }
            val hour = wheel(1, 12, if (hour24 % 12 == 0) 12 else hour24 % 12, Array(12) { String.format(Locale.US, "%02d", it + 1) }, if (gu) "કલાક" else "Hour")
            val minute = wheel(0, 59, safe % 60, Array(60) { String.format(Locale.US, "%02d", it) }, if (gu) "મિનિટ" else "Minute")
            val period = wheel(0, 1, hour24 / 12, arrayOf("AM", "PM"), "AM / PM")
            val layout = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER
                listOf(hour, minute, period).forEach { addView(it, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)) }
            }
            val dialog = AlertDialog.Builder(context)
                .setTitle(if (gu) "સમય પસંદ કરો" else "Select time")
                .setView(layout)
                .setNegativeButton(if (gu) "રદ કરો" else "Cancel", null)
                .setPositiveButton(if (gu) "પસંદ કરો" else "Set") { _, _ ->
                    onPicked(field, String.format(Locale.US, "%02d:%02d %s", hour.value, minute.value, if (period.value == 0) "AM" else "PM"))
                }.create()
            dialog.setOnDismissListener { onDismiss() }
            dialog.show()
            onDispose { dialog.setOnDismissListener(null); dialog.dismiss() }
        }
    }
}
