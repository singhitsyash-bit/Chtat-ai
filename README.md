# My AI Assistant (Android starter)

This is a starter Android Studio project in Kotlin.

## Included
- Basic chat screen
- Online chat API integration for OpenAI-compatible chat-completions endpoints
- Settings for endpoint URL, API key, and model
- Hindi speech-to-text input through Android SpeechRecognizer
- Hindi text-to-speech output support is initialized (automatic speaking can be added to the response flow)

## Important limitations
- `Offline demo` is deliberately labelled as a demo. It is NOT a real offline language model.
- To get genuine offline AI, download a compatible on-device model and integrate a runtime such as MediaPipe LLM Inference or llama.cpp. Model size and device RAM determine whether it runs smoothly.
- Do not put a private production API key directly in an app distributed to others. A backend proxy is safer.
- This starter does not yet build an APK by itself; open the project in Android Studio and build it there.

## Build
1. Install Android Studio on a computer.
2. Open this folder as a project.
3. Let Gradle sync.
4. Build > Build Bundle(s) / APK(s) > Build APK(s).

A phone-only build workflow is not guaranteed. GitHub is for storing the source; it does not itself compile this project.
