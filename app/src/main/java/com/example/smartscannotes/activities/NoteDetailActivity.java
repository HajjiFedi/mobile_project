package com.example.smartscannotes.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.smartscannotes.R;
import com.example.smartscannotes.database.DatabaseHelper;
import com.example.smartscannotes.models.Note;
import com.example.smartscannotes.network.AIApiClient;
import com.google.firebase.auth.FirebaseAuth;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * NoteDetailActivity.java — Shows the content of a note and lets the user save it.
 *
 * This activity has TWO modes depending on how it was opened:
 *
 *   MODE 1 — NEW NOTE (coming from CaptureActivity):
 *     Intent contains "SCANNED_TEXT" → show the OCR text, empty title, empty summary
 *     Saving → calls dbHelper.insertNote() to create a new row in SQLite
 *
 *   MODE 2 — EXISTING NOTE (coming from NotesListActivity):
 *     Intent contains "NOTE_ID" → load the note from SQLite and fill all fields
 *     Saving → calls dbHelper.updateNote() to update the existing row
 *
 * Orientation rotation is handled with onSaveInstanceState / onRestoreInstanceState.
 */
public class NoteDetailActivity extends AppCompatActivity {

    // Keys for Intent extras — must match what CaptureActivity and NotesListActivity send
    public static final String EXTRA_SCANNED_TEXT = "SCANNED_TEXT";
    public static final String EXTRA_NOTE_ID      = "NOTE_ID";

    // Keys for saving state on rotation
    private static final String STATE_TITLE   = "state_title";
    private static final String STATE_SUMMARY = "state_summary";

    // UI references
    private EditText  editTitle;
    private TextView  textRawContent;
    private TextView  textSummary;
    private TextView  labelSummary;
    private Button    btnSummarize;

    // Database helper
    private DatabaseHelper dbHelper;

    // The currently displayed note — null if this is a brand-new unsaved note
    private Note currentNote;

    // Whether we are editing an existing note or creating a new one
    private boolean isExistingNote = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_note_detail);

        // Find all views
        editTitle      = findViewById(R.id.editTitle);
        textRawContent = findViewById(R.id.textRawContent);
        textSummary    = findViewById(R.id.textSummary);
        labelSummary   = findViewById(R.id.labelSummary);
        btnSummarize   = findViewById(R.id.btnSummarize);
        Button btnSave = findViewById(R.id.btnSave);
        Button btnBack = findViewById(R.id.btnBack);

        dbHelper = new DatabaseHelper(this);

        // -----------------------------------------------------------------------
        // Determine which MODE we are in by checking what extras the Intent carries.
        // getIntent() returns the Intent that started this Activity.
        // -----------------------------------------------------------------------
        Intent intent = getIntent();

        if (intent.hasExtra(EXTRA_SCANNED_TEXT)) {
            // ── MODE 1: New note from CaptureActivity ──────────────────────────
            String scannedText = intent.getStringExtra(EXTRA_SCANNED_TEXT);
            textRawContent.setText(scannedText);
            isExistingNote = false;

        } else if (intent.hasExtra(EXTRA_NOTE_ID)) {
            // ── MODE 2: Existing note from NotesListActivity ───────────────────
            long noteId = intent.getLongExtra(EXTRA_NOTE_ID, -1);
            currentNote = dbHelper.getNoteById(noteId);

            if (currentNote != null) {
                // Fill all fields with the note's saved data
                editTitle.setText(currentNote.getTitle());
                textRawContent.setText(currentNote.getRawText());

                // Only show summary section if a summary was previously saved
                if (currentNote.getSummary() != null && !currentNote.getSummary().isEmpty()) {
                    showSummary(currentNote.getSummary());
                }
                isExistingNote = true;
            } else {
                Toast.makeText(this, "Note not found.", Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
        } else {
            // Should never happen — close gracefully
            finish();
            return;
        }

        // --- Save button ---
        btnSave.setOnClickListener(v -> saveNote());

        // --- Back button ---
        btnBack.setOnClickListener(v -> finish());

        // --- Summarize button — calls HuggingFace API via OkHttp ---
        btnSummarize.setOnClickListener(v -> summarizeText());
    }

    // -----------------------------------------------------------------------
    // saveNote — reads the current screen content and saves to SQLite.
    //
    // Two paths:
    //   isExistingNote = false → INSERT a new row (dbHelper.insertNote)
    //   isExistingNote = true  → UPDATE the existing row (dbHelper.updateNote)
    // -----------------------------------------------------------------------
    private void saveNote() {
        // Read the title the user typed
        String title = editTitle.getText().toString().trim();

        // If the user left the title empty, use "Untitled Note" as the default
        if (title.isEmpty()) {
            title = getString(R.string.untitled);
        }

        // Read the raw text currently shown on screen
        String rawText  = textRawContent.getText().toString();

        // Read the summary (may be empty if Summarize was never tapped)
        String summary  = textSummary.getText().toString();

        // Get today's date formatted as "yyyy-MM-dd" (e.g. "2026-04-19")
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                .format(new Date());

        // Get the Firebase UID of the current user
        String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        if (!isExistingNote) {
            // ── MODE 1: Create and insert a brand-new note ─────────────────────
            // We use the 6-argument constructor (no id — SQLite will assign one)
            Note newNote = new Note(title, rawText, summary, "", date, userId);
            long newId = dbHelper.insertNote(newNote);

            if (newId != -1) {
                Toast.makeText(this, "Note saved!", Toast.LENGTH_SHORT).show();
                finish(); // go back to NotesListActivity
            } else {
                Toast.makeText(this, "Failed to save note.", Toast.LENGTH_SHORT).show();
            }

        } else {
            // ── MODE 2: Update the existing note ───────────────────────────────
            // Keep the original id, userId, and date — only update editable fields
            currentNote.setTitle(title);
            currentNote.setSummary(summary);
            dbHelper.updateNote(currentNote);
            Toast.makeText(this, "Note updated!", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    // -----------------------------------------------------------------------
    // summarizeText — sends the raw OCR text to HuggingFace and shows the result.
    //
    // Steps:
    //   1. Disable the Summarize button and show a "loading" message
    //   2. Create an AIApiClient and call summarize()
    //   3. The callback is called on a BACKGROUND thread when done
    //   4. We use runOnUiThread() to update the UI (only the main thread can touch UI)
    // -----------------------------------------------------------------------
    private void summarizeText() {
        String rawText = textRawContent.getText().toString().trim();

        if (rawText.isEmpty()) {
            Toast.makeText(this, "No text to summarize.", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show loading state — disable button so user can't tap twice
        btnSummarize.setEnabled(false);
        btnSummarize.setText("Summarizing...");

        // Create the API client and send the request
        AIApiClient apiClient = new AIApiClient();
        apiClient.summarize(rawText, new AIApiClient.SummaryCallback() {

            @Override
            public void onSuccess(String summary) {
                // This runs on a background thread — must switch to UI thread to update views
                runOnUiThread(() -> {
                    btnSummarize.setEnabled(true);
                    btnSummarize.setText("✦ Summarize with AI");
                    showSummary(summary);

                    // Auto-save the summary into the current note object
                    // so it gets stored in SQLite when Save is tapped
                    if (currentNote != null) {
                        currentNote.setSummary(summary);
                    }
                });
            }

            @Override
            public void onFailure(String errorMessage) {
                // Also runs on background thread — switch to UI thread
                runOnUiThread(() -> {
                    btnSummarize.setEnabled(true);
                    btnSummarize.setText("✦ Summarize with AI");
                    Toast.makeText(NoteDetailActivity.this,
                            "Summary failed: " + errorMessage,
                            Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    // -----------------------------------------------------------------------
    // showSummary — makes the summary section visible and fills it with text.
    // Called after the AI returns a result (Step 6) or when loading an
    // existing note that already has a saved summary.
    // -----------------------------------------------------------------------
    public void showSummary(String summaryText) {
        labelSummary.setVisibility(View.VISIBLE);
        textSummary.setVisibility(View.VISIBLE);
        textSummary.setText(summaryText);
    }

    // -----------------------------------------------------------------------
    // onSaveInstanceState — called by Android BEFORE the Activity is destroyed
    // due to rotation or going to background.
    //
    // We save whatever the user has typed so it isn't lost during rotation.
    // The Bundle is a key-value store for small amounts of data.
    // -----------------------------------------------------------------------
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        // Save the current values of the editable fields
        outState.putString(STATE_TITLE,   editTitle.getText().toString());
        outState.putString(STATE_SUMMARY, textSummary.getText().toString());
    }

    // -----------------------------------------------------------------------
    // onRestoreInstanceState — called AFTER onCreate when Android restores
    // a previously saved state (i.e., after rotation).
    //
    // We restore what the user had typed before the rotation.
    // -----------------------------------------------------------------------
    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        // Restore the saved values back into the fields
        String savedTitle   = savedInstanceState.getString(STATE_TITLE, "");
        String savedSummary = savedInstanceState.getString(STATE_SUMMARY, "");

        editTitle.setText(savedTitle);

        if (!savedSummary.isEmpty()) {
            showSummary(savedSummary);
        }
    }
}
