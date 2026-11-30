package com.fastnote.app

import android.graphics.Color
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NoteAdapter(
    private val notes: List<Note>,
    private val onToggleComplete: (Note, Boolean) -> Unit,
    private val onDeleteClick: (Note) -> Unit
) : RecyclerView.Adapter<NoteAdapter.NoteViewHolder>() {

    private val accentColors = listOf(
        "#2563EB",
        "#0284C7",
        "#4F46E5",
        "#F59E0B",
        "#0D9488"
    )

    private val cardTints = listOf(
        "#FFFFFF",
        "#F0F9FF",
        "#EEF2FF",
        "#FFFBEB",
        "#F0FDFA"
    )

    class NoteViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val cardNote: MaterialCardView = view.findViewById(R.id.cardNote)
        val viewColorStrip: View = view.findViewById(R.id.viewColorStrip)
        val cbCompleted: CheckBox = view.findViewById(R.id.cbCompleted)
        val tvTitle: TextView = view.findViewById(R.id.tvItemTitle)
        val tvContent: TextView = view.findViewById(R.id.tvItemContent)
        val tvAlarmBadge: TextView = view.findViewById(R.id.tvAlarmBadge)
        val btnDelete: ImageButton = view.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NoteViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_note, parent, false)
        return NoteViewHolder(view)
    }

    override fun onBindViewHolder(holder: NoteViewHolder, position: Int) {
        val note = notes[position]
        val colorIndex = position % accentColors.size

        holder.viewColorStrip.setBackgroundColor(Color.parseColor(accentColors[colorIndex]))
        holder.cardNote.setCardBackgroundColor(Color.parseColor(cardTints[colorIndex]))

        holder.tvTitle.text = note.title ?: "Untitled"
        holder.tvContent.text = note.content ?: ""
        holder.tvContent.visibility = if (note.content.isNullOrBlank()) View.GONE else View.VISIBLE

        holder.cbCompleted.setOnCheckedChangeListener(null)
        holder.cbCompleted.isChecked = note.isCompleted

        if (note.isCompleted) {
            holder.tvTitle.paintFlags = holder.tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            holder.tvTitle.alpha = 0.5f
        } else {
            holder.tvTitle.paintFlags = holder.tvTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            holder.tvTitle.alpha = 1.0f
        }

        val alarmTime = note.alarmTimeMillis
        if (alarmTime != null && alarmTime > 0L) {
            val formatter = SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault())
            holder.tvAlarmBadge.text = "Goal Alarm: ${formatter.format(Date(alarmTime))}"
            holder.tvAlarmBadge.visibility = View.VISIBLE
        } else {
            holder.tvAlarmBadge.visibility = View.GONE
        }

        holder.cbCompleted.setOnCheckedChangeListener { _, isChecked ->
            onToggleComplete(note, isChecked)
        }

        holder.btnDelete.setOnClickListener {
            onDeleteClick(note)
        }
    }

    override fun getItemCount(): Int = notes.size
}