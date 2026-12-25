# APK build notes

The repository includes a GitHub Actions workflow at `.github/workflows/build-apk.yml`. It builds `app-debug.apk` with JDK 17, Gradle 8.9, and Android Gradle Plugin 8.7.3, then exposes the APK as a workflow artifact.

The current execution environment used to prepare this source archive does not contain the Android SDK or Gradle installation and cannot reach the Gradle distribution server. Therefore an APK binary could not be compiled or verified here. The source and CI workflow are prepared so the APK can be built in Android Studio or GitHub Actions.
