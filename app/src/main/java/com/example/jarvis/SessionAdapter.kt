package com.example.jarvis

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class SessionAdapter(
    private var sessions: List<ChatSession>,
    private val onSessionClick: (ChatSession) -> Unit,
    private val onDeleteClick: (ChatSession) -> Unit
) : RecyclerView.Adapter<SessionAdapter.SessionViewHolder>() {

    inner class SessionViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.sessionIcon)
        val title: TextView = view.findViewById(R.id.sessionTitle)
        val btnDelete: ImageButton = view.findViewById(R.id.btnDeleteSession)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SessionViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_chat_session, parent, false)
        return SessionViewHolder(view)
    }

    override fun onBindViewHolder(holder: SessionViewHolder, position: Int) {
        val session = sessions[position]
        holder.title.text = session.title
        holder.itemView.setOnClickListener { onSessionClick(session) }
        holder.itemView.setOnLongClickListener {
            onDeleteClick(session)
            true
        }
        holder.btnDelete.setOnClickListener {
            onDeleteClick(session)
        }
    }

    override fun getItemCount(): Int = sessions.size

    fun updateSessions(newSessions: List<ChatSession>) {
        sessions = newSessions
        notifyDataSetChanged()
    }
}
