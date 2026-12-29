package org.fossify.notes.dialogs

import android.app.Activity
import android.content.DialogInterface.BUTTON_NEUTRAL
import android.content.DialogInterface.BUTTON_POSITIVE
import org.fossify.commons.extensions.*
import org.fossify.notes.R
import org.fossify.notes.databinding.DialogTrackerItemBinding
import org.fossify.notes.models.TrackerItem
import org.fossify.notes.models.formatTrackerNumber
import org.fossify.notes.models.parseTrackerNumber

/**
 * Adds or edits one Tracker row. [item] is null when adding. [onDelete] is only offered when editing.
 */
class EditTrackerItemDialog(
    val activity: Activity,
    val item: TrackerItem?,
    onDelete: (() -> Unit)? = null,
    callback: (name: String, current: Double?, total: Double?, extra: String) -> Unit
) {
    init {
        val binding = DialogTrackerItemBinding.inflate(activity.layoutInflater).apply {
            if (item != null) {
                trackerItemName.setText(item.name)
                trackerItemCurrent.setText(item.current?.let { formatTrackerNumber(it) } ?: "")
                trackerItemTotal.setText(item.total?.let { formatTrackerNumber(it) } ?: "")
                trackerItemExtra.setText(item.extra)
            }
        }

        val builder = activity.getAlertDialogBuilder()
            .setPositiveButton(org.fossify.commons.R.string.ok, null)
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
        if (item != null && onDelete != null) {
            builder.setNeutralButton(org.fossify.commons.R.string.delete, null)
        }

        builder.apply {
            activity.setupDialogStuff(binding.root, this) { alertDialog ->
                alertDialog.showKeyboard(if (item == null) binding.trackerItemName else binding.trackerItemCurrent)
                alertDialog.getButton(BUTTON_POSITIVE).setOnClickListener {
                    val name = binding.trackerItemName.value
                    val currentText = binding.trackerItemCurrent.value
                    val totalText = binding.trackerItemTotal.value
                    val current = currentText.parseTrackerNumber()
                    val total = totalText.parseTrackerNumber()
                    when {
                        name.isEmpty() -> activity.toast(org.fossify.commons.R.string.empty_name)
                        (currentText.isNotBlank() && current == null) || (totalText.isNotBlank() && total == null) -> activity.toast(R.string.tracker_invalid_number)
                        else -> {
                            callback(name, current, total, binding.trackerItemExtra.value.trim())
                            alertDialog.dismiss()
                        }
                    }
                }

                if (item != null && onDelete != null) {
                    alertDialog.getButton(BUTTON_NEUTRAL).setOnClickListener {
                        onDelete()
                        alertDialog.dismiss()
                    }
                }
            }
        }
    }
}
