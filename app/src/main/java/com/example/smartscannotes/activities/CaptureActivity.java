package com.example.smartscannotes.activities;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.smartscannotes.R;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * CaptureActivity.java — Camera screen with OCR.
 *
 * What this activity does step by step:
 *   1. Checks if the app has camera permission
 *      → If NOT: asks the user for permission (Android popup)
 *      → If YES: starts the camera preview
 *   2. Shows a live camera preview using CameraX's PreviewView
 *   3. When user taps "Scan":
 *      a. Takes a photo (in memory — no file saved to disk)
 *      b. Passes the photo to ML Kit Text Recognition
 *      c. ML Kit returns all the text it found in the photo
 *      d. Sends that text to NoteDetailActivity via Intent
 */
public class CaptureActivity extends AppCompatActivity {

    // Request code for camera permission — any integer, used to identify the request
    // when the result comes back in onRequestPermissionsResult()
    private static final int CAMERA_PERMISSION_CODE = 100;

    // CameraX use cases:
    // ImageCapture is the use case responsible for taking a photo
    private ImageCapture imageCapture;

    // ExecutorService runs camera operations on a background thread
    // (camera work must NOT run on the main UI thread — it would freeze the app)
    private ExecutorService cameraExecutor;

    // UI references
    private PreviewView previewView;
    private TextView textProcessing;
    private Button btnScan;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_capture);

        // Find views
        previewView     = findViewById(R.id.previewView);
        textProcessing  = findViewById(R.id.textProcessing);
        btnScan         = findViewById(R.id.btnScan);

        // Create a single background thread for camera operations
        cameraExecutor = Executors.newSingleThreadExecutor();

        // -----------------------------------------------------------------------
        // Camera permission check
        // ContextCompat.checkSelfPermission returns PERMISSION_GRANTED or PERMISSION_DENIED
        // -----------------------------------------------------------------------
        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            // Permission already granted → start camera immediately
            startCamera();
        } else {
            // Permission not granted yet → ask the user
            // Android will show a popup: "Allow SmartScanNotes to take photos?"
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{android.Manifest.permission.CAMERA},
                    CAMERA_PERMISSION_CODE
            );
        }

        // --- Scan button ---
        btnScan.setOnClickListener(v -> takePhotoAndRecognize());

        // --- Cancel button → go back ---
        findViewById(R.id.btnCancel).setOnClickListener(v -> finish());
    }

    // -----------------------------------------------------------------------
    // onRequestPermissionsResult — called by Android after the user
    // taps Allow or Deny on the permission popup.
    // requestCode matches CAMERA_PERMISSION_CODE we used above.
    // -----------------------------------------------------------------------
    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == CAMERA_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // User tapped Allow → start the camera
                startCamera();
            } else {
                // User tapped Deny → show a message and close this screen
                Toast.makeText(this, "Camera permission is required to scan documents.",
                        Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }

    // -----------------------------------------------------------------------
    // startCamera — sets up and starts the CameraX camera preview.
    //
    // CameraX uses "use cases" — each use case is a specific camera operation:
    //   Preview      → shows the live feed on PreviewView
    //   ImageCapture → lets us take a photo
    //
    // ProcessCameraProvider binds the use cases to this Activity's lifecycle.
    // When the Activity is paused, camera stops. When resumed, it restarts.
    // -----------------------------------------------------------------------
    private void startCamera() {
        // ListenableFuture = a result that will be available in the future (async)
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                // Get the camera provider (now that it's ready)
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

                // --- Use case 1: Preview ---
                // Connects the camera output to our PreviewView
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                // --- Use case 2: ImageCapture ---
                // Configured for maximum quality (we need clear text for OCR)
                imageCapture = new ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                        .build();

                // Use the BACK camera (facing away from the user)
                CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;

                // Unbind any previously bound use cases before rebinding
                cameraProvider.unbindAll();

                // Bind both use cases to this activity's lifecycle
                // "this" as LifecycleOwner means: camera runs while this Activity is alive
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageCapture);

            } catch (ExecutionException | InterruptedException e) {
                Toast.makeText(this, "Failed to start camera: " + e.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }

        }, ContextCompat.getMainExecutor(this)); // run on the main thread
    }

    // -----------------------------------------------------------------------
    // takePhotoAndRecognize — takes a photo and runs ML Kit OCR on it.
    //
    // takePicture(executor, callback) is non-blocking:
    //   → takes the photo on the background thread (cameraExecutor)
    //   → calls onCaptureSuccess() when done
    // -----------------------------------------------------------------------
    private void takePhotoAndRecognize() {
        if (imageCapture == null) return;

        // Disable the scan button and show "Reading text..." while processing
        btnScan.setEnabled(false);
        textProcessing.setVisibility(View.VISIBLE);

        // takePicture with in-memory callback — no file is saved to disk
        imageCapture.takePicture(cameraExecutor, new ImageCapture.OnImageCapturedCallback() {

            @Override
            public void onCaptureSuccess(@NonNull ImageProxy imageProxy) {
                // This callback runs on the background thread (cameraExecutor)
                // imageProxy wraps the captured photo as a YUV image in memory
                runTextRecognition(imageProxy);
            }

            @Override
            public void onError(@NonNull ImageCaptureException exception) {
                // Photo capture failed
                runOnUiThread(() -> {
                    btnScan.setEnabled(true);
                    textProcessing.setVisibility(View.GONE);
                    Toast.makeText(CaptureActivity.this,
                            "Capture failed: " + exception.getMessage(),
                            Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    // -----------------------------------------------------------------------
    // runTextRecognition — sends the captured image to ML Kit.
    //
    // InputImage.fromMediaImage() converts the CameraX ImageProxy into a
    // format that ML Kit understands. It needs the rotation degrees so it
    // can orient the text correctly regardless of how the phone is held.
    //
    // TextRecognition.getClient() returns the OCR engine.
    // .process(image) is async — returns a Task that completes when done.
    // -----------------------------------------------------------------------
    @androidx.camera.core.ExperimentalGetImage
    private void runTextRecognition(ImageProxy imageProxy) {
        // Convert ImageProxy → InputImage (ML Kit format)
        android.media.Image mediaImage = imageProxy.getImage();
        if (mediaImage == null) {
            imageProxy.close();
            return;
        }

        InputImage image = InputImage.fromMediaImage(
                mediaImage,
                imageProxy.getImageInfo().getRotationDegrees() // corrects for phone rotation
        );

        // Get ML Kit text recognizer — uses the Latin script model (covers English, French, etc.)
        TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);

        recognizer.process(image)
                .addOnSuccessListener(visionText -> {
                    // visionText.getText() returns ALL recognized text as one String
                    String extractedText = visionText.getText();
                    imageProxy.close(); // IMPORTANT: always close the proxy when done

                    runOnUiThread(() -> {
                        textProcessing.setVisibility(View.GONE);

                        if (extractedText.isEmpty()) {
                            // No text was found in the image
                            btnScan.setEnabled(true);
                            Toast.makeText(this, "No text found. Try again with better lighting.",
                                    Toast.LENGTH_LONG).show();
                        } else {
                            // Text found → send it to NoteDetailActivity
                            Intent intent = new Intent(CaptureActivity.this, NoteDetailActivity.class);
                            // putExtra passes the scanned text as a String extra
                            // NoteDetailActivity will read it with getStringExtra("SCANNED_TEXT")
                            intent.putExtra("SCANNED_TEXT", extractedText);
                            startActivity(intent);
                            finish(); // close CaptureActivity — user doesn't need to come back here
                        }
                    });
                })
                .addOnFailureListener(e -> {
                    imageProxy.close();
                    runOnUiThread(() -> {
                        btnScan.setEnabled(true);
                        textProcessing.setVisibility(View.GONE);
                        Toast.makeText(this, "OCR failed: " + e.getMessage(),
                                Toast.LENGTH_SHORT).show();
                    });
                });
    }

    // -----------------------------------------------------------------------
    // onDestroy — called when the Activity is closed.
    // We shut down the background thread to free up system resources.
    // -----------------------------------------------------------------------
    @Override
    protected void onDestroy() {
        super.onDestroy();
        cameraExecutor.shutdown(); // stop the background camera thread
    }
}
