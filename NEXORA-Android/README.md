# NEXORA AI — Android

Native Android AI chat starter with dark UI and Hindi/English replies.

## Build
Open this folder in Android Studio, or run `gradle assembleDebug`. APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## AI setup
The app calls OpenAI Chat Completions using the API key entered in Settings. API usage may cost money. Never commit an API key to GitHub.

## Current scope
- Native Android chat UI
- Hindi/Hinglish/English assistant behavior
- API key stored in private app preferences
- No phone-control actions; future phone actions must request explicit permission first

Package: `com.nexora.ai`
