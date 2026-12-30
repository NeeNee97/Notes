package org.fossify.notes.models

import kotlinx.serialization.Serializable
import java.math.BigDecimal

/**
 * One row of a "Tracker" note: a name, how far you are, the total, and an optional bracketed extra.
 * Numbers may have decimals. [current] and [total] may be empty (a partial entry, e.g. a series with no numbers yet).
 */
@Serializable
data class TrackerItem(
    val id: Int,
    val name: String,
    val current: Double? = null,
    val total: Double? = null,
    val extra: String = ""
) {
    /** "4/5 (126)", "13/13 (F)", "4/5" or "4" */
    fun progressText(): String {
        val cur = current?.let { formatTrackerNumber(it) } ?: ""
        val numbers = if (total != null) "$cur/${formatTrackerNumber(total)}" else cur
        return if (extra.isNotBlank()) "$numbers (${extra.trim()})".trim() else numbers
    }

    fun toPlainText(): String {
        val progress = progressText()
        return if (progress.isEmpty()) name else "$name  $progress"
    }

    /** Finished like a ticked checklist entry: there is a total and the current number reached it. */
    fun isFinished() = total != null && current != null && current >= total

    fun withCurrentPlusOne() = copy(current = addOneTo(current ?: 0.0))

    fun withTotalPlusOne() = if (total == null) this else copy(total = addOneTo(total))

    /** The extra only counts as a number when the whole text is one; "F" or "126a" stay untouched. */
    fun extraAsNumber(): Double? = extra.parseTrackerNumber()

    fun withExtraPlusOne(): TrackerItem {
        val number = extraAsNumber() ?: return this
        return copy(extra = formatTrackerNumber(addOneTo(number)))
    }
}

/** A tap adds 1 and drops the decimals: 45 -> 46, 45.5 -> 46. */
fun addOneTo(value: Double): Double = kotlin.math.floor(value) + 1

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
