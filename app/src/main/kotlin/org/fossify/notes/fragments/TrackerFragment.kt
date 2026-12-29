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
import org.fossify.notes.adapters.TrackerAdapter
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
    private val adapter = TrackerAdapter(onEdit = ::editItem, onChange = ::replaceItem, onReordered = ::itemsReordered)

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
            items.add(TrackerItem(nextId(), name, current, total, extra))
            saveAndUpdate()
        }
    }

    private fun editItem(item: TrackerItem) {
        EditTrackerItemDialog(requireActivity(), item, onDelete = {
            items.removeAll { it.id == item.id }
            saveAndUpdate()
        }) { name, current, total, extra ->
            val index = items.indexOfFirst { it.id == item.id }
            if (index != -1) {
                items[index] = item.copy(name = name, current = current, total = total, extra = extra)
                saveAndUpdate()
            }
        }
    }

    private fun replaceItem(old: TrackerItem, new: TrackerItem) {
        val index = items.indexOfFirst { it.id == old.id }
        if (index != -1 && items[index] != new) {
            items[index] = new
            saveAndUpdate()
        }
    }

    private fun itemsReordered(newOrder: List<TrackerItem>) {
        if (newOrder.map { it.id } != items.map { it.id }) {
            items = newOrder.toMutableList()
            saveNote()
        }
    }

    private fun saveAndUpdate() {
        saveNote()
        updateList()
    }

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
