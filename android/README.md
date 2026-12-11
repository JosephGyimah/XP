# Expense Tracker for Android

Kotlin + Jetpack Compose + Room. Same features as the web app, plus reading Mobile Money and bank texts.

## Install

Download `expense-tracker.apk` from the [latest release](https://github.com/JosephGyimah/XP/releases/tag/android-latest) on your phone and open it.

## Build

Push to `android/` (or run **Actions > Build Android APK > Run workflow**). GitHub builds the APK, runs the tests and
uploads it to the release. To build yourself: open this folder in Android Studio, or run `./gradlew assembleDebug`.

## Set up sync

Sync is optional. Without it the app works fully offline. Do these once:

1. **Make a signing key** (so updates install over the old app and Google sign-in keeps working). With Java installed:
   ```
   keytool -genkeypair -keystore xp.p12 -storetype PKCS12 -alias xp -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=XP"
   keytool -list -v -keystore xp.p12 -storetype PKCS12
   ```
   Note the **SHA1** line. Keep `xp.p12` and its password private. Never commit it.
2. **In GitHub**, Settings > Secrets and variables > Actions, add:
   - `ANDROID_KEYSTORE_PASSWORD`: the password you chose
   - `ANDROID_KEYSTORE_BASE64`: the key file as base64
     (Mac/Linux: `base64 -i xp.p12`, Windows PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("xp.p12"))`)
3. **In the [Firebase console](https://console.firebase.google.com)**:
   - Create a project.
   - Build > Authentication > Sign-in method: turn on **Google**.
   - Build > Firestore Database: create a database. In its **Rules** tab, paste [`firestore.rules`](firestore.rules) and Publish.
   - Project settings > Add app > Android. Package name `com.jk.expensetracker`, and add the SHA1 from step 1.
   - Download `google-services.json`.
4. **In GitHub**, add one more secret, `GOOGLE_SERVICES_JSON`, with the whole contents of that file. Then run the workflow.
5. **On the phone**, install the new APK and go to Settings > Sync across phones > Sign in with Google.
   (The first time you switch to your own key, uninstall the old app first. Save your entries as CSV before that.)

The rules let each person read and write only their own data.

## Code map (`app/src/main/java/com/jk/expensetracker`)

- `data/` database (entries, categories), settings, and `Repository` (all reads and writes)
- `sms/` reading transaction texts: `SmsParser` (pure Kotlin, tested), receiver, inbox import, notification
- `sync/CloudSync.kt` Google sign-in and Firestore sync (on only when the build has `google-services.json`)
- `ui/` screens, components, `AppViewModel`
- `util/` money, dates, CSV

To support a new kind of text: add a sample to `app/src/test/.../SmsParserTest.kt`, run `./gradlew testDebugUnitTest`,
then adjust `SmsParser`. Texts from ordinary phone numbers are ignored on purpose (common scam).
