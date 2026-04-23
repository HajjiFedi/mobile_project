========================================
  SmartScanNotes — Android Project
========================================

Name    : Fedi Hajji
Email   : fedihajji06@gmail.com
App Name: SmartScanNotes

----------------------------------------
Description
----------------------------------------
SmartScanNotes is an Android application written in Java that allows
users to scan physical documents using the device camera, extract text
automatically using OCR (Optical Character Recognition), and generate
AI-powered summaries of the extracted content.

Key features:
  - User authentication (Firebase Email/Password login & registration)
  - Live camera preview using CameraX with one-tap text scanning
  - Automatic text extraction from images using Google ML Kit OCR
  - AI-powered text summarization via HuggingFace Inference API
    (model: facebook/bart-large-cnn)
  - Local note storage using SQLite (offline-first)
  - Searchable notes list by keyword (title, text, or tags)
  - Per-user data isolation using Firebase UID
  - Orientation rotation handled in all activities

----------------------------------------
Technical Stack
----------------------------------------
  - Language         : Java
  - Min SDK          : API 24 (Android 7.0)
  - Camera           : CameraX 1.3.1
  - OCR              : Google ML Kit Text Recognition 16.0.0
  - AI Summarization : HuggingFace Inference API (OkHttp 4.12.0 + Gson 2.10.1)
  - Authentication   : Firebase Authentication 22.3.1
  - Database         : SQLite (SQLiteOpenHelper)
  - UI               : RecyclerView, SearchView, CardView, FloatingActionButton

----------------------------------------
Activities (3)
----------------------------------------
  1. LoginActivity      — Firebase login / register screen
  2. NotesListActivity  — RecyclerView list of notes + search + logout
  3. CaptureActivity    — CameraX preview + ML Kit OCR scanning
  4. NoteDetailActivity — View / edit / summarize / save a note

----------------------------------------
Project Rules Compliance
----------------------------------------
  [✓] Android Studio project (openable, runnable, gradeable)
  [✓] 3+ activities
  [✓] 3+ widget types (RecyclerView, SearchView, EditText, Button,
                        TextView, FloatingActionButton, CardView, PreviewView)
  [✓] Data passed between activities via Intent extras
  [✓] Orientation rotation handled (onSaveInstanceState / onRestoreInstanceState)
  [✓] State persistence (SQLite database, offline)
  [✓] Network library + public API (OkHttp + HuggingFace Inference API)
  [✓] Firebase Authentication (bonus)
========================================
