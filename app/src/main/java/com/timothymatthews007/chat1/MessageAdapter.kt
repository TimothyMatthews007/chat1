package com.timothymatthews007.chat1

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.timothymatthews007.chat1.databinding.ItemMessageBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MessageAdapter(
    private val myAddress: String
) : RecyclerView.Adapter<MessageAdapter.MessageVH>() {

    private val items = mutableListOf<Message>()

    fun submit(messages: List<Message>) {
        items.clear()
        items.addAll(messages)
        notifyDataSetChanged()
    }

    fun append(msg: Message) {
        items.add(msg)
        notifyItemInserted(items.size - 1)
    }

    fun updateDelivery(messageId: String, state: String) {
        val idx = items.indexOfFirst { it.id == messageId }
        if (idx >= 0) {
            items[idx] = items[idx].copy(deliveryState = state)
            notifyItemChanged(idx)
        }
    }

    fun getItemCount() = items.size

    inner class MessageVH(val binding: ItemMessageBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MessageVH {
        val b = ItemMessageBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return MessageVH(b)
    }

    override fun onBindViewHolder(holder: MessageVH, position: Int) {
        val msg = items[position]
        val ctx = holder.binding.root.context

        holder.binding.tvBody.text = msg.body

        val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
        holder.binding.tvTime.text = timeFmt.format(Date(msg.timestamp))

        // Bubble style
        val bubbleRes = if (msg.isFromMe)
            com.timothymatthews007.chat1.R.drawable.bg_bubble_sent
        else
            com.timothymatthews007.chat1.R.drawable.bg_bubble_received

        holder.binding.layoutBubble.setBackgroundResource(bubbleRes)
        holder.binding.tvTime.visibility = if (msg.isFromMe)
            android.view.View.VISIBLE
        else
            android.view.View.INVISIBLE

        // Delivery checkmarks for sent messages
        if (msg.isFromMe) {
            val check = when (msg.deliveryState) {
                "READ"      -> "✓✓ (blue)"
                "DELIVERED" -> "✓✓"
                else        -> "✓"
            }
            holder.binding.tvCheckmark.text = check
        } else {
            holder.binding.tvCheckmark.text = ""
        }
    }

    override fun getItemCount() = items.size
}
