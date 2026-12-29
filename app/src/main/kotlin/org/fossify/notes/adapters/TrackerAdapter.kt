package org.fossify.notes.adapters

import android.util.TypedValue
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.notes.databinding.ItemTrackerBinding
import org.fossify.notes.extensions.getPercentageFontSize
import org.fossify.notes.models.TrackerItem

class TrackerAdapter(
    private val onEdit: (TrackerItem) -> Unit,
    private val onAddOne: (TrackerItem) -> Unit
) : RecyclerView.Adapter<TrackerAdapter.ViewHolder>() {

    private var items = listOf<TrackerItem>()

    init {
        setHasStableIds(true)
    }

    fun submit(newItems: List<TrackerItem>) {
        items = newItems.toList()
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
        fun bind(item: TrackerItem) {
            val context = binding.root.context
            val textColor = context.getProperTextColor()
            val size = context.getPercentageFontSize()
            binding.apply {
                trackerName.text = item.name
                trackerName.setTextColor(textColor)
                trackerName.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
                trackerProgress.text = item.progressText()
                trackerProgress.setTextColor(textColor)
                trackerProgress.setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
                trackerAddOne.applyColorFilter(textColor)
                trackerAddOne.setOnClickListener { onAddOne(item) }
                trackerHolder.setOnClickListener { onEdit(item) }
            }
        }
    }
}
