package org.fossify.notes.models

import kotlinx.serialization.Serializable
import java.math.BigDecimal

/**
 * One row of a "Tracker" note: a name, how far you are, the total, and an optional bracketed extra.
 * Numbers may have decimals. [total] may be empty (then only the current number is shown).
 */
@Serializable
data class TrackerItem(
    val id: Int,
    val name: String,
    val current: Double = 0.0,
    val total: Double? = null,
    val extra: String = ""
) {
    /** "4/5 (126)", "13/13 (F)", "4/5" or "4" */
    fun progressText(): String {
        val numbers = if (total != null) "${formatTrackerNumber(current)}/${formatTrackerNumber(total)}" else formatTrackerNumber(current)
        return if (extra.isNotBlank()) "$numbers (${extra.trim()})" else numbers
    }

    fun toPlainText() = "$name  ${progressText()}"
}

fun formatTrackerNumber(value: Double): String {
    if (value.isNaN() || value.isInfinite()) {
        return "0"
    }

    return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
}

/** Accepts "12", "12.5" and "12,5"; blank gives null. */
fun String.parseTrackerNumber(): Double? {
    val text = trim().replace(',', '.')
    if (text.isEmpty()) {
        return null
    }

    return text.toDoubleOrNull()?.takeIf { !it.isNaN() && !it.isInfinite() }
}

/** The note's stored JSON as plain lines, one per row (for the widget and previews). */
fun trackerPlainText(json: String?): String {
    if (json.isNullOrBlank()) {
        return ""
    }

    return try {
        val type = object : com.google.gson.reflect.TypeToken<List<TrackerItem>>() {}.type
        (com.google.gson.Gson().fromJson<List<TrackerItem>>(json, type) ?: emptyList()).joinToString("\n") { it.toPlainText() }
    } catch (e: Exception) {
        json
    }
}
