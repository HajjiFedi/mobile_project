package com.example.smartscannotes.network;

import com.example.smartscannotes.BuildConfig;

/**
 * Constants.java — Central place for API configuration.
 *
 * The API token is NOT hardcoded here anymore.
 * It is stored in local.properties (which is in .gitignore → never pushed to GitHub).
 * Gradle reads it from local.properties and injects it into BuildConfig at build time.
 * We simply read it from BuildConfig here.
 *
 * We use sshleifer/distilbart-cnn-12-6 — a fast summarization model on HuggingFace.
 */
public class Constants {

    // Token is injected by Gradle from local.properties at build time
    // Never visible in source code → safe to push to GitHub
    public static final String HUGGINGFACE_API_TOKEN = BuildConfig.HUGGINGFACE_TOKEN;

    // HuggingFace Inference API URL (new router format)
    public static final String HUGGINGFACE_API_URL =
            "https://router.huggingface.co/hf-inference/models/sshleifer/distilbart-cnn-12-6";

    // Maximum characters we send to the API — the model has a token limit
    public static final int MAX_INPUT_CHARS = 1000;
}
