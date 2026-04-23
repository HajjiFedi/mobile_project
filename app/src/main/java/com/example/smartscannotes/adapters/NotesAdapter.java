package com.example.smartscannotes.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.smartscannotes.R;
import com.example.smartscannotes.models.Note;

import java.util.List;

/**
 * NotesAdapter.java — The RecyclerView adapter for the notes list.
 *
 * As taught in Les listes.pptx:
 *   - We subclass RecyclerView.Adapter
 *   - We define an inner ViewHolder class that holds references to the views in item_note.xml
 *   - onCreateViewHolder  → inflates item_note.xml (called once per visible row)
 *   - onBindViewHolder    → fills in the data for a specific position (called on scroll)
 *   - getItemCount        → tells RecyclerView how many items there are
 *
 * We also define a listener interface so the Activity can react to clicks without
 * the adapter needing to know anything about Activities or Intents.
 */
public class NotesAdapter extends RecyclerView.Adapter<NotesAdapter.NoteViewHolder> {

    // The full list of notes to display
    private List<Note> noteList;

    // -----------------------------------------------------------------------
    // Listener interface — defines what events the Activity can listen to.
    // The Activity will implement this interface and pass itself as the listener.
    // -----------------------------------------------------------------------
    public interface OnNoteClickListener {
        void onNoteClick(Note note);         // user taps a note → open NoteDetailActivity
        void onNoteLongClick(Note note);     // user long-presses → show delete option
    }

    private OnNoteClickListener listener;

    // Constructor: receives the list of notes and the click listener
    public NotesAdapter(List<Note> noteList, OnNoteClickListener listener) {
        this.noteList = noteList;
        this.listener = listener;
    }

    // -----------------------------------------------------------------------
    // ViewHolder — holds direct references to the views inside item_note.xml.
    // This avoids calling findViewById() every time a row is bound (which is slow).
    // -----------------------------------------------------------------------
    public static class NoteViewHolder extends RecyclerView.ViewHolder {

        TextView textNoteTitle;
        TextView textNoteTags;
        TextView textNoteDate;

        // Constructor: find the views from the inflated item_note.xml
        public NoteViewHolder(@NonNull View itemView) {
            super(itemView);
            textNoteTitle = itemView.findViewById(R.id.textNoteTitle);
            textNoteTags  = itemView.findViewById(R.id.textNoteTags);
            textNoteDate  = itemView.findViewById(R.id.textNoteDate);
        }
    }

    // -----------------------------------------------------------------------
    // onCreateViewHolder — called when RecyclerView needs a NEW row view.
    // We inflate item_note.xml and wrap it in a NoteViewHolder.
    // Only called enough times to fill the screen (then views are recycled).
    // -----------------------------------------------------------------------
    @NonNull
    @Override
    public NoteViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        // LayoutInflater converts item_note.xml into a real View object
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_note, parent, false);
        return new NoteViewHolder(view);
    }

    // -----------------------------------------------------------------------
    // onBindViewHolder — called every time a row scrolls into view.
    // We take the Note at 'position' and fill the holder's TextViews with its data.
    // -----------------------------------------------------------------------
    @Override
    public void onBindViewHolder(@NonNull NoteViewHolder holder, int position) {
        Note note = noteList.get(position); // get the note at this position

        // Fill in the TextViews
        holder.textNoteTitle.setText(note.getTitle());
        holder.textNoteDate.setText(note.getDate());

        // Tags: if null or empty, hide the tags view
        if (note.getTags() != null && !note.getTags().isEmpty()) {
            holder.textNoteTags.setText(note.getTags());
            holder.textNoteTags.setVisibility(View.VISIBLE);
        } else {
            holder.textNoteTags.setVisibility(View.GONE);
        }

        // Single tap → notify the listener (Activity handles the Intent)
        holder.itemView.setOnClickListener(v -> listener.onNoteClick(note));

        // Long press → notify the listener (Activity handles delete dialog)
        holder.itemView.setOnLongClickListener(v -> {
            listener.onNoteLongClick(note);
            return true; // return true = event consumed, don't trigger onClick too
        });
    }

    // -----------------------------------------------------------------------
    // getItemCount — tells RecyclerView how many rows there are in total.
    // -----------------------------------------------------------------------
    @Override
    public int getItemCount() {
        return noteList.size();
    }

    // -----------------------------------------------------------------------
    // updateList — called when the search filter changes.
    // Replaces the current list with a new filtered list and refreshes the UI.
    // notifyDataSetChanged() tells RecyclerView to redraw all visible rows.
    // -----------------------------------------------------------------------
    public void updateList(List<Note> newList) {
        this.noteList = newList;
        notifyDataSetChanged();
    }
}
