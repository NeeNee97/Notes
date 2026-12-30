package org.fossify.notes.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.fossify.commons.extensions.*
import org.fossify.commons.helpers.ensureBackgroundThread
import com.google.android.material.snackbar.Snackbar
import org.fossify.notes.R
import org.fossify.notes.adapters.TrackerAdapter
import org.fossify.notes.adapters.TrackerColumn
import org.fossify.notes.dialogs.EditTrackerValueDialog
import org.fossify.notes.models.formatTrackerNumber
import org.fossify.notes.models.parseTrackerNumber
import org.fossify.notes.databinding.FragmentTrackerBinding
import org.fossify.notes.dialogs.EditTrackerItemDialog
import org.fossify.notes.extensions.updateWidgets
import org.fossify.notes.helpers.NOTE_ID
import org.fossify.notes.helpers.NotesHelper
import org.fossify.notes.models.TrackerItem
import java.io.File

/** A "Tracker" note: rows of name, current/total and an optional (extra). Stored as JSON in the note value. */
class TrackerFragment : NoteFragment() {

    private var noteId = 0L
    private lateinit var binding: FragmentTrackerBinding
    private val adapter = TrackerAdapter(onEdit = ::editItem, onChange = ::replaceItem, onReordered = ::itemsReordered, onLongPress = ::editSingleValue)

    var items = mutableListOf<TrackerItem>()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        binding = FragmentTrackerBinding.inflate(inflater, container, false)
        noteId = requireArguments().getLong(NOTE_ID, 0L)
        binding.trackerList.adapter = adapter
        adapter.attachTo(binding.trackerList)
        setupFragmentColors()
        return binding.root
    }

    override fun onResume() {
        super.onResume()
        loadNoteById(noteId)
    }

    override fun setMenuVisibility(menuVisible: Boolean) {
        super.setMenuVisibility(menuVisible)
        if (menuVisible) {
            activity?.hideKeyboard()
        }
    }

    private fun loadNoteById(noteId: Long) {
        NotesHelper(requireActivity()).getNoteWithId(noteId) { storedNote ->
            if (storedNote != null && activity?.isDestroyed == false) {
                note = storedNote
                items = parseItems(storedNote.getNoteStoredValue(requireActivity()))
                setupFragment()
            }
        }
    }

    private fun parseItems(value: String?): MutableList<TrackerItem> {
        if (value.isNullOrBlank()) {
            return mutableListOf()
        }

        return try {
            val type = object : TypeToken<List<TrackerItem>>() {}.type
            (Gson().fromJson<List<TrackerItem>>(value, type) ?: emptyList()).toMutableList()
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    private fun setupFragment() {
        if (activity == null || requireActivity().isFinishing) {
            return
        }

        setupFragmentColors()
        checkLockState()
        updateList()
    }

    private fun setupFragmentColors() {
        val adjustedPrimaryColor = requireActivity().getProperPrimaryColor()
        binding.trackerFab.apply {
            setColors(
                requireActivity().getProperTextColor(),
                adjustedPrimaryColor,
                adjustedPrimaryColor.getContrastColor()
            )
            setOnClickListener { showNewItemDialog() }
        }

        binding.fragmentPlaceholder.setTextColor(requireActivity().getProperTextColor())
        binding.fragmentPlaceholder2.apply {
            setTextColor(adjustedPrimaryColor)
            underlineText()
            setOnClickListener { showNewItemDialog() }
        }
    }

    override fun checkLockState() {
        if (note == null) {
            return
        }

        binding.apply {
            trackerContentHolder.beVisibleIf(!note!!.isLocked() || shouldShowLockedContent)
            trackerFab.beVisibleIf(!note!!.isLocked() || shouldShowLockedContent)
            setupLockedViews(this.toCommonBinding(), note!!)
        }
    }

    private fun updateList() {
        binding.apply {
            fragmentPlaceholder.beVisibleIf(items.isEmpty())
            fragmentPlaceholder2.beVisibleIf(items.isEmpty())
            trackerList.beVisibleIf(items.isNotEmpty())
        }
        adapter.submit(items)
    }

    private fun nextId() = (items.maxOfOrNull { it.id } ?: 0) + 1

    private fun showNewItemDialog() {
        EditTrackerItemDialog(requireActivity(), null) { name, current, total, extra ->
            val before = snapshot()
            items.add(TrackerItem(nextId(), name, current, total, extra))
            saveAndUpdate()
            offerUndo(before)
        }
    }

    private fun editItem(item: TrackerItem) {
        EditTrackerItemDialog(requireActivity(), item, onDelete = {
            val before = snapshot()
            items.removeAll { it.id == item.id }
            saveAndUpdate()
            offerUndo(before)
        }) { name, current, total, extra ->
            val index = items.indexOfFirst { it.id == item.id }
            if (index != -1) {
                val before = snapshot()
                items[index] = item.copy(name = name, current = current, total = total, extra = extra)
                saveAndUpdate()
                offerUndo(before)
            }
        }
    }

    private fun replaceItem(old: TrackerItem, new: TrackerItem) {
        val index = items.indexOfFirst { it.id == old.id }
        if (index != -1 && items[index] != new) {
            val before = snapshot()
            items[index] = new
            saveAndUpdate()
            offerUndo(before)
        }
    }

    private fun itemsReordered(newOrder: List<TrackerItem>) {
        if (newOrder.size != items.size || newOrder.map { it.id }.toSet() != items.map { it.id }.toSet()) {
            // should never happen; never lose a row because of a bad drag, show the saved list again
            updateList()
            return
        }

        if (newOrder.map { it.id } != items.map { it.id }) {
            val before = snapshot()
            items = newOrder.toMutableList()
            saveNote()
            offerUndo(before)
        }
    }

    private fun saveAndUpdate() {
        saveNote()
        updateList()
    }

    /** Remember the list as it was, so the "Undo" button of the snackbar can put it back. */
    private fun snapshot() = items.toList()

    private fun offerUndo(before: List<TrackerItem>) {
        if (!isAdded || view == null) {
            return
        }

        Snackbar.make(binding.root, R.string.tracker_updated, Snackbar.LENGTH_LONG)
            .setAnchorView(binding.trackerFab)
            .setAction(R.string.tracker_undo) {
                items = before.toMutableList()
                saveAndUpdate()
            }
            .show()
    }

    private fun editSingleValue(item: TrackerItem, column: TrackerColumn) {
        val (label, initial, numeric, allowEmpty) = when (column) {
            TrackerColumn.CURRENT -> SingleEdit(getString(R.string.tracker_current), item.current?.let { formatTrackerNumber(it) } ?: "", true, true)
            TrackerColumn.TOTAL -> SingleEdit(getString(R.string.tracker_total), item.total?.let { formatTrackerNumber(it) } ?: "", true, true)
            TrackerColumn.EXTRA -> SingleEdit(getString(R.string.tracker_extra), item.extra, false, true)
        }

        EditTrackerValueDialog(requireActivity(), label, initial, numeric, allowEmpty) { text ->
            val updated = when (column) {
                TrackerColumn.CURRENT -> item.copy(current = text.parseTrackerNumber())
                TrackerColumn.TOTAL -> item.copy(total = text.parseTrackerNumber())
                TrackerColumn.EXTRA -> item.copy(extra = text)
            }
            replaceItem(item, updated)
        }
    }

    private data class SingleEdit(val label: String, val initial: String, val numeric: Boolean, val allowEmpty: Boolean)

    private fun saveNote() {
        val currentNote = note ?: return
        if (currentNote.path.isNotEmpty() && !currentNote.path.startsWith("content://") && !File(currentNote.path).exists()) {
            return
        }

        if (context == null || activity == null) {
            return
        }

        currentNote.value = getItemsJson()
        ensureBackgroundThread {
            saveNoteValue(currentNote, currentNote.value)
            context?.updateWidgets()
        }
    }

    fun getItemsJson(): String = Gson().toJson(items)

    private fun FragmentTrackerBinding.toCommonBinding(): CommonNoteBinding = this.let {
        object : CommonNoteBinding {
            override val root: View = it.root
            override val noteLockedLayout: View = it.noteLockedLayout
            override val noteLockedImage: ImageView = it.noteLockedImage
            override val noteLockedLabel: TextView = it.noteLockedLabel
            override val noteLockedShow: TextView = it.noteLockedShow
        }
    }
}
