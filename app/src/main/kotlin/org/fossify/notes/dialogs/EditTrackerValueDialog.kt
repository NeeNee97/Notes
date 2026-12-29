package org.fossify.notes.dialogs

import android.app.Activity
import android.content.DialogInterface.BUTTON_POSITIVE
import android.text.InputType
import org.fossify.commons.extensions.*
import org.fossify.notes.R
import org.fossify.notes.databinding.DialogTrackerValueBinding
import org.fossify.notes.models.parseTrackerNumber

/** Edits one single value of a Tracker row (current, total or extra), e.g. to set a .5 to .6. */
class EditTrackerValueDialog(
    val activity: Activity,
    label: String,
    initial: String,
    private val numeric: Boolean,
    private val allowEmpty: Boolean,
    callback: (value: String) -> Unit
) {
    init {
        val binding = DialogTrackerValueBinding.inflate(activity.layoutInflater).apply {
            trackerValueHint.hint = label
            trackerValue.inputType = if (numeric) InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL else InputType.TYPE_CLASS_TEXT
            trackerValue.setText(initial)
            trackerValue.setSelection(initial.length)
        }

        activity.getAlertDialogBuilder()
            .setPositiveButton(org.fossify.commons.R.string.ok, null)
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply {
                activity.setupDialogStuff(binding.root, this) { alertDialog ->
                    alertDialog.showKeyboard(binding.trackerValue)
                    alertDialog.getButton(BUTTON_POSITIVE).setOnClickListener {
                        val text = binding.trackerValue.value.trim()
                        when {
                            text.isEmpty() && !allowEmpty -> activity.toast(R.string.tracker_invalid_number)
                            numeric && text.isNotEmpty() && text.parseTrackerNumber() == null -> activity.toast(R.string.tracker_invalid_number)
                            else -> {
                                callback(text)
                                alertDialog.dismiss()
                            }
                        }
                    }
                }
            }
    }
}
