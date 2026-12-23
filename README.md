# NOVA PHOTO

Android photo editor starter project. Build a debug APK with the GitHub Actions workflow in `.github/workflows/android.yml`.

## Features
- Photo picker and local editing controls
- Preset looks and adjustable image controls
- NOVA AI assistant for guided, on-device preset suggestions
- Red/black and red/blue themes
- Google sign-in screen (requires your own Google OAuth Web Client ID)

## Google sign-in setup
Set `GOOGLE_WEB_CLIENT_ID` as a GitHub Actions repository variable or replace the placeholder in `app/src/main/res/values/strings.xml`. Use an OAuth **Web application** client ID from Google Cloud. Configure the Android OAuth client with the app package and signing certificate as required by Google.

The AI assistant currently applies local preset adjustments and does not call a cloud AI service.
