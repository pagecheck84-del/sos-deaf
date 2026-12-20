# SOS Deaf

Android/Kotlin starter project for direct emergency SMS with a Persian RTL UI. Package: `com.example.sosdeaf`; minSdk 26, target/compile SDK 35.

## Build and run

1. Open this folder in Android Studio (Ladybug or newer), with JDK 17 and Android SDK 35 installed.
2. Allow Gradle to sync. The project uses AGP 8.7.3, Kotlin 2.0.21, Compose, Room, coroutines and Play Services Location.
3. Run on a real Android phone with an active SIM. Configure the three friends in Settings, allow SMS and location, choose a message, then long-press a friend button for one second.
4. Run unit tests locally with `gradle testDebugUnitTest`.

## GitHub Actions

Pushes to `main`, pull requests, and manual runs test the app and build a debug APK. Download the `sos-deaf-debug-apk` artifact from the completed workflow run. The APK is a debug build and is not signed for Play Store release.

## Project structure

```
app/src/main/AndroidManifest.xml
app/src/main/java/com/example/sosdeaf/MainActivity.kt
app/src/main/java/com/example/sosdeaf/data/Models.kt
app/src/main/java/com/example/sosdeaf/sms/MessageBuilder.kt
app/src/main/java/com/example/sosdeaf/sms/SmsSentReceiver.kt
app/src/test/java/com/example/sosdeaf/MessageBuilderTest.kt
.github/workflows/android.yml
```

Direct SMS can incur carrier charges and is not supported on every device/tablet. Android may restrict SMS permissions for Play-distributed apps; distribute/test appropriately. Test emergency flows with consenting contacts and never rely on this app as the only emergency channel. Denied permissions stop the affected action; location failure offers saved-address choices. Contact picking uses Android's system contact picker. Current SMS confirmation reflects the platform's sent-result callback, not carrier delivery/read status.
