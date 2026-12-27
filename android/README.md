# Expense Tracker for Android

Kotlin + Jetpack Compose + Room. Same features as the web app, plus reading Mobile Money and bank texts.

**Airtime subscriptions:** XP also spots trivia, caller tunes and other services that take airtime, from the network's
texts. Open them from Home or Settings > Airtime subscriptions. Tap **Cancel** and XP opens your
messages or dialler with the stop text or code filled in; nothing is sent until you press Send or Call.

## Install

Download `expense-tracker.apk` from the [latest release](https://github.com/JosephGyimah/XP/releases/tag/android-latest) on your phone and open it.

## Build

Push to `android/` (or run **Actions > Build Android APK > Run workflow**). GitHub builds the APK, runs the tests and
uploads it to the release. To build yourself: open this folder in Android Studio, or run `./gradlew assembleDebug`.

## Sync across phones

Sync is already set up. On the phone: Settings > Sync > **Sign in with Google**.
Each person can read and write only their own data ([`firestore.rules`](firestore.rules)).

The repo includes the Firebase settings (`app/google-services.json`) and a signing key (`app/xp-debug.p12`, password `xpdebug`).
The key is shared and meant for personal use. To use your own Firebase project or a private key:

1. Make a key: `keytool -genkeypair -keystore xp.p12 -storetype PKCS12 -alias xp -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=XP"`
   and get its SHA1 with `keytool -list -v -keystore xp.p12 -storetype PKCS12`.
2. In the [Firebase console](https://console.firebase.google.com): create a project, turn on **Google** sign-in,
   create a Firestore database and publish `firestore.rules`, then add an Android app `com.jk.expensetracker` with your SHA1
   and download `google-services.json`.
3. In GitHub, Settings > Secrets and variables > Actions, add `ANDROID_KEYSTORE_BASE64` (the key as base64, e.g. `base64 -i xp.p12`),
   `ANDROID_KEYSTORE_PASSWORD`, and `GOOGLE_SERVICES_JSON` (the file's contents). The build uses these over the repo files.

Switching keys means uninstalling the old app first, so export your entries as CSV before that.

## Code map (`app/src/main/java/com/jk/expensetracker`)

- `data/` database (entries, categories), settings, and `Repository` (all reads and writes)
- `sms/` reading transaction texts: `SmsParser` (pure Kotlin, tested), receiver, inbox import, notification
- `sms/SubscriptionParser.kt` spotting airtime subscription texts (pure Kotlin, tested in `SubscriptionParserTest`);
  the list lives in the `subscriptions` table and `ui/screens/SubscriptionsScreen.kt`
- `sync/CloudSync.kt` Google sign-in and Firestore sync (on only when the build has `google-services.json`)
- `ui/AppRoot.kt` the four sections side by side, with `ui/components/Swipe.kt` for swiping along the tab bar
- `ui/screens/` one file per screen, `ui/components/` the buttons, cards, charts and icons they share, `AppViewModel`.
  Saving money out in a category with no budget goes through `CategoryBudgetScreen` first
- `ui/glass/` the liquid glass: `GlassColors.kt` (colours and wallpaper) and `Glass.kt` (`frosted()` for cards, `liquidGlass()`
  for floating controls). Bent edges need Android 13, blur needs Android 12; older phones get a plain see-through look
- `util/` money, dates, CSV

To support a new kind of text: add a sample to `app/src/test/.../SmsParserTest.kt`, run `./gradlew testDebugUnitTest`,
then adjust `SmsParser`. Texts from ordinary phone numbers are ignored on purpose (common scam).
