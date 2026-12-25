# Chat AI — Android app

A native Kotlin Android chat app with a Hindi voice-input button, text-to-speech replies, chat context for online conversations, encrypted on-device API settings, and an Offline Demo mode.

## What works

- Native Android chat interface with user/assistant message bubbles.
- Hindi speech-to-text input (requires microphone permission and an Android speech-recognition service).
- Hindi text-to-speech replies using the voice installed on the phone.
- OpenAI-compatible Chat Completions API support.
- Multi-turn online chat context for the current app session.
- API settings stored using AndroidX EncryptedSharedPreferences.
- Clear-conversation action.
- HTTPS-only API endpoint validation.

## Important notes

- **Offline Demo is not an AI model.** It only returns a clearly labelled sample response. A real offline assistant requires a separately licensed/downloaded on-device model and an inference runtime.
- Online AI requires an API key and model from a compatible provider. The API key is saved encrypted on the device, but requests are sent to the provider you configure. Do not share your key or use a key you are not authorized to use.
- This starter calls the provider directly from the phone. For a public production app, use your own backend proxy so that API access, quotas, and abuse controls can be managed centrally.
- The included workflow builds a **debug APK**. A Play Store/release APK needs a release signing key and a separate signed-release configuration.

## Build with Android Studio

1. Install Android Studio and a JDK 17.
2. Open this `ChatAI-Android` folder as an existing project.
3. Install/use Gradle 8.9 and generate the wrapper once with `gradle wrapper --gradle-version 8.9` (the repository does not include a prebuilt wrapper binary).
4. Open the folder in Android Studio and let it sync. Android Gradle Plugin 8.7.3 requires Gradle 8.9.
5. Install Android SDK Platform 35 when prompted.
6. Select **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
7. The debug APK is created at `app/build/outputs/apk/debug/app-debug.apk`.

## Build using GitHub Actions

1. Create a GitHub repository and upload the contents of this folder to its `main` branch.
2. Open the repository's **Actions** tab.
3. Select **Build Chat AI APK**, then choose **Run workflow** (or push a commit to `main`).
4. When the workflow finishes, open its run and download the `Chat-AI-debug-APK` artifact.

## Project settings

- Application ID: `com.example.myaiassistant`
- Minimum Android version: Android 8.0 (API 26)
- Target/compile SDK: 35
- Version: 1.1
