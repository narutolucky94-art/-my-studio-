# NEXORA AI — Android

Native Android AI chat starter with dark UI and Hindi/English replies.

## Build
Open this folder in Android Studio, or run `gradle assembleDebug`. APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## AI setup
The app uses the Google Gemini Developer API with the `gemini-2.5-flash` model. Create a Gemini API key in Google AI Studio and enter it in the app Settings. The app stores the key in private app preferences. Never commit an API key to GitHub.

The Gemini API free tier has model and rate limits. Google may use free-tier content to improve its products. Check current terms and limits before use.

## Current scope
- Native Android chat UI
- Hindi/Hinglish/English assistant behavior
- Gemini API key stored in private app preferences
- No phone-control actions; future phone actions must request explicit permission first

Package: `com.nexora.ai`
