package org.fossify.notes.adapters

import android.annotation.SuppressLint
import android.graphics.Paint
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.removeBit
import org.fossify.notes.helpers.DONE_CHECKLIST_ITEM_ALPHA
import org.fossify.notes.databinding.ItemTrackerBinding
import org.fossify.notes.extensions.config
import org.fossify.notes.extensions.getPercentageFontSize
import org.fossify.notes.models.TrackerItem
import org.fossify.notes.models.formatTrackerNumber

enum class TrackerColumn { CURRENT, TOTAL, EXTRA }

/**
 * Rows of a Tracker note. Tapping the name edits the row; tapping a number (current, total, or a numeric extra)
 * adds 1 to it; the + button adds 1 to the current number; the handle on the right reorders rows.
 */
class TrackerAdapter(
    private val onEdit: (TrackerItem) -> Unit,
    private val onChange: (old: TrackerItem, new: TrackerItem) -> Unit,
    private val onReordered: (List<TrackerItem>) -> Unit,
    private val onLongPress: (TrackerItem, TrackerColumn) -> Unit
) : RecyclerView.Adapter<TrackerAdapter.ViewHolder>() {

    private var items = mutableListOf<TrackerItem>()

    private val touchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
        override fun onMove(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
            val from = viewHolder.bindingAdapterPosition
            val to = target.bindingAdapterPosition
            if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) {
                return false
            }

            // A fast drag can jump over several rows at once, so this has to be a real move.
            // (A swap would send the row sitting at the target position to the far end of the jump.)
            items.add(to, items.removeAt(from))
            notifyItemMoved(from, to)
            return true
        }

        override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {}

        override fun isLongPressDragEnabled() = false

        override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
            super.clearView(recyclerView, viewHolder)
            onReordered(items.toList())
        }
    })

    init {
        setHasStableIds(true)
    }

    fun attachTo(recyclerView: RecyclerView) {
        touchHelper.attachToRecyclerView(recyclerView)
    }

    @SuppressLint("NotifyDataSetChanged")
    fun submit(newItems: List<TrackerItem>) {
        items = newItems.toMutableList()
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size

    override fun getItemId(position: Int) = items[position].id.toLong()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return ViewHolder(ItemTrackerBinding.inflate(LayoutInflater.from(parent.context), parent, false))
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    inner class ViewHolder(private val binding: ItemTrackerBinding) : RecyclerView.ViewHolder(binding.root) {
        @SuppressLint("ClickableViewAccessibility")
        fun bind(item: TrackerItem) {
            val context = binding.root.context
            val textColor = context.getProperTextColor()
            val size = context.getPercentageFontSize()
            binding.apply {
                listOf(trackerName, trackerCurrent, trackerSlash, trackerTotal, trackerExtra).forEach {
                    it.setTextColor(textColor)
                    it.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
                }

                trackerName.text = item.name
                trackerName.setOnClickListener { onEdit(item) }

                trackerCurrent.text = item.current?.let { formatTrackerNumber(it) } ?: ""
                trackerCurrent.setOnClickListener { onChange(item, item.withCurrentPlusOne()) }
                trackerCurrent.setOnLongClickListener { onLongPress(item, TrackerColumn.CURRENT); true }

                trackerSlash.beVisibleIf(item.total != null)
                trackerTotal.beVisibleIf(item.total != null)
                trackerTotal.text = item.total?.let { formatTrackerNumber(it) } ?: ""
                // 0 = Total touches the Extra column, 1 = the original gap, more = wider (set in Settings)
                val gap = (context.resources.getDimensionPixelSize(org.fossify.commons.R.dimen.normal_margin) * context.config.trackerExtraSpacing).toInt()
                trackerTotal.setPaddingRelative(trackerTotal.paddingStart, trackerTotal.paddingTop, gap, trackerTotal.paddingBottom)
                trackerTotal.setOnClickListener { onChange(item, item.withTotalPlusOne()) }
                trackerTotal.setOnLongClickListener { onLongPress(item, TrackerColumn.TOTAL); true }

                val hasExtra = item.extra.isNotBlank()
                trackerExtra.visibility = if (hasExtra) View.VISIBLE else View.INVISIBLE
                trackerExtra.text = if (hasExtra) "(${item.extra.trim()})" else ""
                trackerExtra.setOnClickListener {
                    if (item.extraAsNumber() != null) {
                        onChange(item, item.withExtraPlusOne())
                    }
                }

                trackerExtra.setOnLongClickListener { onLongPress(item, TrackerColumn.EXTRA); true }

                // like the checklist: finished rows (current >= total) are dimmed and crossed out
                val done = item.isFinished()
                listOf(trackerName, trackerCurrent, trackerSlash, trackerTotal, trackerExtra).forEach {
                    it.paintFlags = if (done) it.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG else it.paintFlags.removeBit(Paint.STRIKE_THRU_TEXT_FLAG)
                    it.alpha = if (done) DONE_CHECKLIST_ITEM_ALPHA else 1f
                }

                trackerAddOne.applyColorFilter(textColor)
                trackerAddOne.setOnClickListener { onChange(item, item.withCurrentPlusOne()) }

                trackerDragHandle.applyColorFilter(textColor)
                trackerDragHandle.setOnTouchListener { _, event ->
                    if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                        touchHelper.startDrag(this@ViewHolder)
                    }
                    false
                }
            }
        }
    }
}
