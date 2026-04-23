package com.example.smartscannotes.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.smartscannotes.models.Note;

import java.util.ArrayList;
import java.util.List;

/**
 * DatabaseHelper.java — Manages our SQLite database.
 *
 * We extend SQLiteOpenHelper (as taught in SQLite-cours.pptx).
 * This class handles:
 *   - Creating the database and table the first time the app runs (onCreate)
 *   - Upgrading the schema when we release a new version (onUpgrade)
 *   - Insert, read, and delete operations on the "notes" table
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    // -----------------------------------------------------------------------
    // Constants — we define everything as constants so we never mistype a
    // column name as a raw string somewhere in the code.
    // -----------------------------------------------------------------------

    private static final String DATABASE_NAME    = "smartscannotes.db"; // file saved at /data/data/com.example.smartscannotes/databases/
    private static final int    DATABASE_VERSION = 1;                   // increase this number when you change the schema

    // Table name
    public static final String TABLE_NOTES       = "notes";

    // Column names (match the fields in Note.java)
    public static final String COL_ID            = "_id";        // SQLite convention: primary key starts with underscore
    public static final String COL_TITLE         = "title";
    public static final String COL_RAW_TEXT      = "raw_text";
    public static final String COL_SUMMARY       = "summary";
    public static final String COL_TAGS          = "tags";
    public static final String COL_DATE          = "date";
    public static final String COL_USER_ID       = "user_id";   // Firebase UID

    // SQL statement to create the table
    // INTEGER PRIMARY KEY AUTOINCREMENT → SQLite generates the id automatically
    // TEXT NOT NULL → the column cannot be empty
    private static final String SQL_CREATE_TABLE =
            "CREATE TABLE " + TABLE_NOTES + " (" +
            COL_ID       + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
            COL_TITLE    + " TEXT NOT NULL, " +
            COL_RAW_TEXT + " TEXT NOT NULL, " +
            COL_SUMMARY  + " TEXT, " +           // summary can be null (not yet generated)
            COL_TAGS     + " TEXT, " +            // tags can be null (not yet generated)
            COL_DATE     + " TEXT NOT NULL, " +
            COL_USER_ID  + " TEXT NOT NULL" +
            ")";

    // -----------------------------------------------------------------------
    // Constructor
    // We call super() with the database name and version.
    // Android will call onCreate() if the DB doesn't exist yet,
    // or onUpgrade() if the version number increased.
    // -----------------------------------------------------------------------
    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    // -----------------------------------------------------------------------
    // onCreate — called ONCE when the database file doesn't exist yet.
    // This is where we create our table.
    // -----------------------------------------------------------------------
    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(SQL_CREATE_TABLE); // execSQL runs any SQL that doesn't return data
    }

    // -----------------------------------------------------------------------
    // onUpgrade — called when DATABASE_VERSION increases.
    // Simple strategy: drop the old table and recreate it.
    // (In a real production app you would migrate data instead.)
    // -----------------------------------------------------------------------
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_NOTES);
        onCreate(db); // recreate
    }

    // -----------------------------------------------------------------------
    // INSERT a note into the database.
    // Returns the row id assigned by SQLite, or -1 if it failed.
    //
    // ContentValues is a key/value map:
    //   key   = column name (String)
    //   value = the data to store in that column
    // -----------------------------------------------------------------------
    public long insertNote(Note note) {
        SQLiteDatabase db = getWritableDatabase(); // open DB in write mode

        ContentValues values = new ContentValues();
        values.put(COL_TITLE,    note.getTitle());
        values.put(COL_RAW_TEXT, note.getRawText());
        values.put(COL_SUMMARY,  note.getSummary());
        values.put(COL_TAGS,     note.getTags());
        values.put(COL_DATE,     note.getDate());
        values.put(COL_USER_ID,  note.getUserId());

        long newId = db.insert(TABLE_NOTES, null, values);
        db.close(); // always close when done
        return newId;
    }

    // -----------------------------------------------------------------------
    // GET ALL notes belonging to a specific user (identified by Firebase UID).
    // Returns a List of Note objects.
    //
    // We use rawQuery() with a WHERE clause to filter by user_id.
    // The Cursor lets us iterate row by row over the results.
    // -----------------------------------------------------------------------
    public List<Note> getNotesByUser(String userId) {
        List<Note> notes = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase(); // open DB in read-only mode

        // "?" is a placeholder; the actual value is passed as the second argument
        // This prevents SQL injection (never concatenate user input directly into SQL)
        Cursor cursor = db.rawQuery(
                "SELECT * FROM " + TABLE_NOTES + " WHERE " + COL_USER_ID + " = ? ORDER BY _id DESC",
                new String[]{userId}
        );

        // Move to the first row; if the table is empty, moveToFirst() returns false
        if (cursor.moveToFirst()) {
            do {
                // getColumnIndexOrThrow returns the column number for a given column name
                // then we call getString/getLong on that column number
                Note note = new Note(
                        cursor.getLong  (cursor.getColumnIndexOrThrow(COL_ID)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_TITLE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_RAW_TEXT)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_SUMMARY)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_TAGS)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_DATE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_ID))
                );
                notes.add(note);
            } while (cursor.moveToNext()); // keep iterating until no more rows
        }

        cursor.close(); // always close the Cursor when done
        db.close();
        return notes;
    }

    // -----------------------------------------------------------------------
    // GET a single note by its id.
    // Returns the Note object, or null if not found.
    // -----------------------------------------------------------------------
    public Note getNoteById(long id) {
        SQLiteDatabase db = getReadableDatabase();

        Cursor cursor = db.rawQuery(
                "SELECT * FROM " + TABLE_NOTES + " WHERE " + COL_ID + " = ?",
                new String[]{String.valueOf(id)}
        );

        Note note = null;
        if (cursor.moveToFirst()) {
            note = new Note(
                    cursor.getLong  (cursor.getColumnIndexOrThrow(COL_ID)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_TITLE)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_RAW_TEXT)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_SUMMARY)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_TAGS)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_DATE)),
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_ID))
            );
        }

        cursor.close();
        db.close();
        return note;
    }

    // -----------------------------------------------------------------------
    // UPDATE an existing note (called when the user edits and saves a note
    // that was already in the database).
    // db.update() returns the number of rows affected (should be 1).
    // -----------------------------------------------------------------------
    public void updateNote(Note note) {
        SQLiteDatabase db = getWritableDatabase();

        ContentValues values = new ContentValues();
        values.put(COL_TITLE,    note.getTitle());
        values.put(COL_RAW_TEXT, note.getRawText());
        values.put(COL_SUMMARY,  note.getSummary());
        values.put(COL_TAGS,     note.getTags());

        // "WHERE _id = ?" — only update the row with this specific id
        db.update(TABLE_NOTES, values, COL_ID + " = ?",
                new String[]{String.valueOf(note.getId())});
        db.close();
    }

    // -----------------------------------------------------------------------
    // DELETE a note by its id.
    // The "?" placeholder is replaced by the actual id at runtime.
    // -----------------------------------------------------------------------
    public void deleteNote(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete(TABLE_NOTES, COL_ID + " = ?", new String[]{String.valueOf(id)});
        db.close();
    }

    // -----------------------------------------------------------------------
    // SEARCH notes by keyword (looks in title, raw_text, and tags).
    // Uses SQL LIKE with % wildcards: %keyword% means "contains keyword".
    // -----------------------------------------------------------------------
    public List<Note> searchNotes(String keyword, String userId) {
        List<Note> notes = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();

        String pattern = "%" + keyword + "%"; // e.g. "%math%" matches "mathematics"

        Cursor cursor = db.rawQuery(
                "SELECT * FROM " + TABLE_NOTES + " WHERE " + COL_USER_ID + " = ? AND (" +
                COL_TITLE    + " LIKE ? OR " +
                COL_RAW_TEXT + " LIKE ? OR " +
                COL_TAGS     + " LIKE ?) ORDER BY _id DESC",
                new String[]{userId, pattern, pattern, pattern}
        );

        if (cursor.moveToFirst()) {
            do {
                Note note = new Note(
                        cursor.getLong  (cursor.getColumnIndexOrThrow(COL_ID)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_TITLE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_RAW_TEXT)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_SUMMARY)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_TAGS)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_DATE)),
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_USER_ID))
                );
                notes.add(note);
            } while (cursor.moveToNext());
        }

        cursor.close();
        db.close();
        return notes;
    }
}
