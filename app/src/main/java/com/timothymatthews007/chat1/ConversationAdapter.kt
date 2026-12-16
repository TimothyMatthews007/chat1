package com.timothymatthews007.chat1

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.timothymatthews007.chat1.databinding.ItemConversationBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ConversationAdapter(
    private val onClick: (Conversation) -> Unit
) : RecyclerView.Adapter<ConversationAdapter.ConvVH>() {

    private val items = mutableListOf<Conversation>()

    fun submit(list: List<Conversation>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    inner class ConvVH(val binding: ItemConversationBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ConvVH {
        val b = ItemConversationBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ConvVH(b)
    }

    override fun onBindViewHolder(holder: ConvVH, position: Int) {
        val c = items[position]
        holder.binding.tvName.text = c.name ?: c.address
        holder.binding.tvLastMsg.text = c.lastMessage
        holder.binding.tvDate.text =
            SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(c.lastTimestamp))
        holder.binding.tvRcsBadge.visibility =
            if (c.isRcs) android.view.View.VISIBLE else android.view.View.GONE
        holder.binding.root.setOnClickListener { onClick(c) }
    }

    override fun getItemCount() = items.size
}
