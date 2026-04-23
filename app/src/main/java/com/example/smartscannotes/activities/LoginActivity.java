package com.example.smartscannotes.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.smartscannotes.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * LoginActivity.java — Handles user login and registration using Firebase Auth.
 *
 * How Firebase Auth works:
 *   - FirebaseAuth is the main Firebase class we interact with
 *   - signInWithEmailAndPassword()  → checks email+password against Firebase
 *   - createUserWithEmailAndPassword() → creates a new account in Firebase
 *   - Both are ASYNCHRONOUS: they run in the background and call a listener when done
 *   - On success: we get a FirebaseUser object with a unique uid (user ID)
 *   - On failure: we get an Exception with an error message
 *
 * Flow:
 *   App opens → LoginActivity checks if user is already logged in
 *     → if YES: skip login, go straight to NotesListActivity
 *     → if NO:  show login form
 */
public class LoginActivity extends AppCompatActivity {

    // FirebaseAuth is the entry point to all Firebase Authentication operations
    private FirebaseAuth mAuth;

    // UI references
    private EditText editEmail;
    private EditText editPassword;
    private TextView textError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        // Get the FirebaseAuth instance (singleton — one instance for the whole app)
        mAuth = FirebaseAuth.getInstance();

        // -----------------------------------------------------------------------
        // Auto-login check:
        // getCurrentUser() returns the last logged-in user stored on the device.
        // If it's not null, the user is already authenticated → skip the login screen.
        // -----------------------------------------------------------------------
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser != null) {
            // User is already logged in — go directly to the notes list
            goToNotesList();
            return; // stop onCreate here, don't inflate the login layout
        }

        // Find views
        editEmail    = findViewById(R.id.editEmail);
        editPassword = findViewById(R.id.editPassword);
        textError    = findViewById(R.id.textError);
        Button btnLogin    = findViewById(R.id.btnLogin);
        Button btnRegister = findViewById(R.id.btnRegister);

        // --- Login button ---
        btnLogin.setOnClickListener(v -> {
            String email    = editEmail.getText().toString().trim();
            String password = editPassword.getText().toString().trim();

            // Basic validation before calling Firebase
            if (!validateInput(email, password)) return;

            // Disable buttons while waiting for Firebase response
            setButtonsEnabled(false);

            // signInWithEmailAndPassword — sends credentials to Firebase
            // addOnCompleteListener is called when Firebase responds (success or failure)
            mAuth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(this, task -> {
                        setButtonsEnabled(true);
                        if (task.isSuccessful()) {
                            // Login worked — go to notes list
                            goToNotesList();
                        } else {
                            // Login failed — show the error message from Firebase
                            showError(task.getException().getMessage());
                        }
                    });
        });

        // --- Register button ---
        btnRegister.setOnClickListener(v -> {
            String email    = editEmail.getText().toString().trim();
            String password = editPassword.getText().toString().trim();

            if (!validateInput(email, password)) return;

            setButtonsEnabled(false);

            // createUserWithEmailAndPassword — creates a new account in Firebase
            mAuth.createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener(this, task -> {
                        setButtonsEnabled(true);
                        if (task.isSuccessful()) {
                            // Account created and automatically logged in
                            goToNotesList();
                        } else {
                            showError(task.getException().getMessage());
                        }
                    });
        });
    }

    // -----------------------------------------------------------------------
    // validateInput — checks that the user filled in both fields.
    // Returns true if valid, false if something is missing.
    // -----------------------------------------------------------------------
    private boolean validateInput(String email, String password) {
        if (email.isEmpty()) {
            showError("Please enter your email address");
            return false;
        }
        if (password.isEmpty()) {
            showError("Please enter your password");
            return false;
        }
        if (password.length() < 6) {
            showError("Password must be at least 6 characters");
            return false;
        }
        return true;
    }

    // -----------------------------------------------------------------------
    // showError — makes the error TextView visible and sets its text.
    // -----------------------------------------------------------------------
    private void showError(String message) {
        textError.setText(message);
        textError.setVisibility(View.VISIBLE);
    }

    // -----------------------------------------------------------------------
    // setButtonsEnabled — disables both buttons while a Firebase call is
    // in progress, so the user can't tap twice.
    // -----------------------------------------------------------------------
    private void setButtonsEnabled(boolean enabled) {
        findViewById(R.id.btnLogin).setEnabled(enabled);
        findViewById(R.id.btnRegister).setEnabled(enabled);
    }

    // -----------------------------------------------------------------------
    // goToNotesList — navigates to NotesListActivity and closes LoginActivity.
    // finish() removes LoginActivity from the back stack so pressing Back
    // from the notes list doesn't bring the user back to the login screen.
    // -----------------------------------------------------------------------
    private void goToNotesList() {
        Intent intent = new Intent(this, NotesListActivity.class);
        startActivity(intent);
        finish(); // close LoginActivity — user can't go back to it with the Back button
    }

    // -----------------------------------------------------------------------
    // onSaveInstanceState — saves the email field before rotation.
    // We do NOT save the password field for security reasons.
    // -----------------------------------------------------------------------
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (editEmail != null) {
            outState.putString("state_email", editEmail.getText().toString());
        }
    }

    // -----------------------------------------------------------------------
    // onRestoreInstanceState — restores the email field after rotation.
    // The user won't have to re-type their email address.
    // -----------------------------------------------------------------------
    @Override
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
        String savedEmail = savedInstanceState.getString("state_email", "");
        if (!savedEmail.isEmpty() && editEmail != null) {
            editEmail.setText(savedEmail);
        }
    }
}
