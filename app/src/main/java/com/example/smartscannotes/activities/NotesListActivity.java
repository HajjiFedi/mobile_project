package com.example.smartscannotes.activities;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.SearchView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.smartscannotes.R;
import com.example.smartscannotes.adapters.NotesAdapter;
import com.example.smartscannotes.database.DatabaseHelper;
import com.example.smartscannotes.models.Note;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.List;

/**
 * NotesListActivity.java — The home screen of the app.
 *
 * Updated in Step 3:
 *   - Replaced TEMP_USER_ID with real Firebase UID from FirebaseAuth
 *   - Added logout button (long-press the title bar)
 *   - Added auth guard: if no user is logged in, redirect to LoginActivity
 */
public class NotesListActivity extends AppCompatActivity implements NotesAdapter.OnNoteClickListener {

    // UI references
    private RecyclerView recyclerView;
    private NotesAdapter adapter;
    private TextView textEmpty;

    // Database helper (from Step 1)
    private DatabaseHelper dbHelper;

    // Firebase Auth instance — used to get current user and to log out
    private FirebaseAuth mAuth;

    // The current user's unique ID from Firebase — used to filter notes in SQLite
    private String currentUserId;

    // Keeps track of the current search query so it survives rotation
    private String currentSearchQuery = "";

    // Key used to save/restore the search query in the Bundle
    private static final String STATE_SEARCH_QUERY = "state_search_query";

    // Reference to the SearchView so we can restore its text after rotation
    private SearchView searchView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notes_list);

        // Get Firebase Auth instance
        mAuth = FirebaseAuth.getInstance();

        // -----------------------------------------------------------------------
        // Auth guard — if somehow this activity opens without a logged-in user,
        // redirect to LoginActivity immediately.
        // -----------------------------------------------------------------------
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        // Store the real Firebase UID — this is the unique ID for this user
        // Every note saved will be tagged with this ID (as we set up in DatabaseHelper)
        currentUserId = currentUser.getUid();

        // Initialize the database helper
        dbHelper = new DatabaseHelper(this);

        // Find views
        recyclerView = findViewById(R.id.recyclerViewNotes);
        textEmpty    = findViewById(R.id.textEmpty);

        // --- Set up RecyclerView ---
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        List<Note> notes = dbHelper.getNotesByUser(currentUserId);
        adapter = new NotesAdapter(notes, this);
        recyclerView.setAdapter(adapter);
        updateEmptyState(notes);

        // --- SearchView listener ---
        searchView = findViewById(R.id.searchView);
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {

            @Override
            public boolean onQueryTextChange(String newText) {
                // Save the query so we can restore it after rotation
                currentSearchQuery = (newText == null) ? "" : newText.trim();

                if (currentSearchQuery.isEmpty()) {
                    List<Note> allNotes = dbHelper.getNotesByUser(currentUserId);
                    adapter.updateList(allNotes);
                    updateEmptyState(allNotes);
                } else {
                    List<Note> filtered = dbHelper.searchNotes(currentSearchQuery, currentUserId);
                    adapter.updateList(filtered);
                    updateEmptyState(filtered);
                }
                return true;
            }

            @Override
            public boolean onQueryTextSubmit(String query) {
                return false;
            }
        });

        // --- FAB click → go to CaptureActivity ---
        FloatingActionButton fabScan = findViewById(R.id.fabScan);
        fabScan.setOnClickListener(v -> {
            Intent intent = new Intent(NotesListActivity.this, CaptureActivity.class);
            startActivity(intent);
        });

        // --- Logout button → confirm then sign out ---
        findViewById(R.id.btnLogout).setOnClickListener(v ->
            new AlertDialog.Builder(this)
                    .setTitle("Logout")
                    .setMessage("Are you sure you want to log out?")
                    .setPositiveButton("Logout", (dialog, which) -> logout())
                    .setNegativeButton("Cancel", null)
                    .show()
        );
    }

    // -----------------------------------------------------------------------
    // onResume — refresh list every time screen comes back into view
    // (e.g., after saving a new note from NoteDetailActivity)
    // -----------------------------------------------------------------------
    @Override
    protected void onResume() {
        super.onResume();
        if (currentUserId != null) {
            List<Note> notes = dbHelper.getNotesByUser(currentUserId);
            adapter.updateList(notes);
            updateEmptyState(notes);
        }
    }

    // -----------------------------------------------------------------------
    // onNoteClick — tap a note → open NoteDetailActivity and pass the note ID
    // -----------------------------------------------------------------------
    @Override
    public void onNoteClick(Note note) {
        Intent intent = new Intent(this, NoteDetailActivity.class);
        intent.putExtra("NOTE_ID", note.getId());
        startActivity(intent);
    }

    // -----------------------------------------------------------------------
    // onNoteLongClick — long press → show delete confirmation dialog
    // -----------------------------------------------------------------------
    @Override
    public void onNoteLongClick(Note note) {
        new AlertDialog.Builder(this)
                .setTitle("Delete note")
                .setMessage("Are you sure you want to delete \"" + note.getTitle() + "\"?")
                .setPositiveButton(R.string.delete, (dialog, which) -> {
                    dbHelper.deleteNote(note.getId());
                    List<Note> updated = dbHelper.getNotesByUser(currentUserId);
                    adapter.updateList(updated);
                    updateEmptyState(updated);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // -----------------------------------------------------------------------
    // logout — signs out from Firebase, then goes back to LoginActivity
    // -----------------------------------------------------------------------
    private void logout() {
        mAuth.signOut(); // clears the saved session from the device
        Intent intent = new Intent(this, LoginActivity.class);
        startActivity(intent);
        finish(); // close NotesListActivity so Back button doesn't return here
    }

    // -----------------------------------------------------------------------
    // updateEmptyState — show/hide "No notes yet" message
    // -----------------------------------------------------------------------
    private void updateEmptyState(List<Note> notes) {
        if (notes.isEmpty()) {
            textEmpty.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            textEmpty.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
        }
    }

    // -----------------------------------------------------------------------
    // onSaveInstanceState — saves the current search query before rotation
    // destroys the Activity. The Bundle holds small key-value data.
    // -----------------------------------------------------------------------
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_SEARCH_QUERY, currentSearchQuery);
    }

    // -----------------------------------------------------------------------
    // onRestoreInstanceState — called after onCreate when Android is restoring
    // a rotated Activity. We re-apply the saved search query to the SearchView
    // so the user sees exactly what they had before the rotation.
    // -----------------------------------------------------------------------
    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        String savedQuery = savedInstanceState.getString(STATE_SEARCH_QUERY, "");
        if (!savedQuery.isEmpty()) {
            // setQuery(text, submit=false) restores the text without re-triggering search
            // (onQueryTextChange will fire naturally and filter the list)
            searchView.setQuery(savedQuery, false);
        }
    }
}
