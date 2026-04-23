package com.example.smartscannotes.network;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * AIApiClient.java — Sends text to HuggingFace API and returns the summary.
 *
 * How an OkHttp call works:
 *   1. Build a Request object (URL + headers + body)
 *   2. Call client.newCall(request).enqueue(callback)
 *      → enqueue() runs the request on a BACKGROUND THREAD (non-blocking)
 *      → when the server responds, one of two methods is called:
 *           onResponse() — server replied (check if it was successful)
 *           onFailure()  — network error (no internet, timeout, etc.)
 *
 * The HuggingFace request format (JSON body):
 *   { "inputs": "text to summarize here" }
 *
 * The HuggingFace response format (JSON):
 *   [ { "summary_text": "the summary here" } ]
 *   → It's a JSON ARRAY with one object inside, containing "summary_text"
 */
public class AIApiClient {

    // MediaType tells the server what format our request body is in
    // "application/json" means we're sending JSON
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    // OkHttpClient with extended timeouts — HuggingFace free tier can take
    // up to 30 seconds to "wake up" a model that hasn't been used recently
    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)  // time to establish connection
            .readTimeout(60, TimeUnit.SECONDS)     // time to wait for server response
            .writeTimeout(30, TimeUnit.SECONDS)    // time to send the request body
            .build();

    // Gson parses JSON strings into Java objects and vice versa
    private final Gson gson = new Gson();

    // -----------------------------------------------------------------------
    // SummaryCallback — interface for returning the result to the Activity.
    //
    // Because the network call runs on a background thread, we can't return
    // the result directly (the method would return before the network finishes).
    // Instead, we use a callback: the Activity passes in an object that has
    // onSuccess() and onFailure() methods, and we call them when done.
    // -----------------------------------------------------------------------
    public interface SummaryCallback {
        void onSuccess(String summary);      // called when API returns a summary
        void onFailure(String errorMessage); // called when something goes wrong
    }

    // -----------------------------------------------------------------------
    // summarize — sends the text to HuggingFace and returns a summary.
    //
    // @param inputText  the raw OCR text to summarize
    // @param callback   the Activity's listener (called on background thread)
    // -----------------------------------------------------------------------
    public void summarize(String inputText, SummaryCallback callback) {

        // Trim input to MAX_INPUT_CHARS to avoid exceeding the model's token limit
        String trimmedText = inputText.length() > Constants.MAX_INPUT_CHARS
                ? inputText.substring(0, Constants.MAX_INPUT_CHARS)
                : inputText;

        // ── Step 1: Build the JSON body ──────────────────────────────────────
        // We create a JSON object: { "inputs": "..." }
        // JsonObject is from Gson — it represents a JSON object in Java
        JsonObject jsonBody = new JsonObject();
        jsonBody.addProperty("inputs", trimmedText);

        // Convert the JsonObject to a JSON string, then wrap it as a RequestBody
        RequestBody body = RequestBody.create(jsonBody.toString(), JSON);

        // ── Step 2: Build the HTTP Request ───────────────────────────────────
        // We set:
        //   URL     → HuggingFace model endpoint
        //   Header  → Authorization: Bearer <token>  (identifies our account)
        //   Header  → Content-Type: application/json  (tells server body is JSON)
        //   Body    → the JSON we built above
        Request request = new Request.Builder()
                .url(Constants.HUGGINGFACE_API_URL)
                .addHeader("Authorization", "Bearer " + Constants.HUGGINGFACE_API_TOKEN)
                .addHeader("Content-Type", "application/json")
                .post(body)
                .build();

        // ── Step 3: Send the request asynchronously ──────────────────────────
        // enqueue() runs the request on a background thread.
        // The anonymous Callback object handles the response.
        client.newCall(request).enqueue(new Callback() {

            // Called when there is NO network connection or a timeout
            @Override
            public void onFailure(Call call, IOException e) {
                callback.onFailure("Network error: " + e.getMessage());
            }

            // Called when the server responds (could still be an error response)
            @Override
            public void onResponse(Call call, Response response) throws IOException {
                // response.body().string() reads the full JSON response as a String
                // We MUST close the body after reading — otherwise we leak memory
                String responseBody = response.body().string();

                if (!response.isSuccessful()) {
                    // Server responded but with an error code (e.g., 401 = wrong token,
                    // 503 = model is loading — HuggingFace free tier loads models on demand)
                    if (response.code() == 503) {
                        callback.onFailure("Model is loading, please try again in 20 seconds.");
                    } else if (response.code() == 401) {
                        callback.onFailure("Invalid API token. Check Constants.java.");
                    } else {
                        callback.onFailure("API error " + response.code() + ": " + responseBody);
                    }
                    return;
                }

                // ── Step 4: Parse the JSON response ─────────────────────────
                // Expected format: [ { "summary_text": "..." } ]
                // We parse it as a JsonArray, get the first element,
                // then read the "summary_text" field from it.
                try {
                    JsonArray jsonArray = gson.fromJson(responseBody, JsonArray.class);
                    JsonObject firstResult = jsonArray.get(0).getAsJsonObject();
                    String summary = firstResult.get("summary_text").getAsString();
                    callback.onSuccess(summary);

                } catch (Exception e) {
                    // JSON parsing failed — unexpected response format
                    callback.onFailure("Failed to parse response: " + e.getMessage());
                }
            }
        });
    }
}
