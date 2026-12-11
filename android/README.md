# Expense Tracker (Android)

Android version of JK's expense tracker. Same features as the web version, plus it reads
Mobile Money and bank transaction texts and turns them into entries to check and save.
All data stays on the phone (Room database). No internet permission.

Stack: Kotlin, Jetpack Compose (Material 3), Room, Navigation Compose. minSdk 26 (Android 8), targetSdk 35.

## Build the APK

Option A, no Android Studio needed (GitHub Actions, workflow in the repo root at .github/workflows/android.yml):
1. Push changes under android/ to the repo (already set up in JosephGyimah/XP).
2. Open the repo's Actions tab. The "Build APK" workflow runs on every push (or press "Run workflow").
3. When it finishes, the APK is on the repo's Releases page under "Android app (latest build)" as expense-tracker.apk (also under the run's Artifacts).

Option B, Android Studio:
1. File > Open, pick this folder, let Gradle sync.
2. Build > Build App Bundle(s) / APK(s) > Build APK(s). The file is `app/build/outputs/apk/debug/app-debug.apk`.
   Or plug in the phone with USB debugging on and press Run.

Option C, command line with the Android SDK installed: `./gradlew assembleDebug` (needs JDK 17+ and `ANDROID_HOME` or `local.properties` with `sdk.dir=...`).

## Install on the phone
1. Copy `app-debug.apk` to the phone (WhatsApp to yourself, Google Drive, USB) and tap it.
2. Allow "Install unknown apps" for the app you opened it from when Android asks.
3. If Play Protect warns about an unknown developer, choose "Install anyway" (it's your own debug build).
4. In the app: Settings > Transaction texts > turn on "Read new texts automatically" and allow SMS and notifications.
   Use "Find transactions in my texts" to pull in past MoMo and bank texts.
   On Android 13+, if the SMS permission is greyed out: Android Settings > Apps > Expense Tracker > ⋮ > "Allow restricted settings", then try again.

## Code map (app/src/main/java/com/jk/expensetracker)
- `ExpenseApp.kt`           creates the single Repository (database + settings)
- `data/`                   Room entities (`Category`, `Tx`), DAOs, `AppDatabase`, `Prefs` (currency, auto-read), `Repository`
- `sms/SmsParser.kt`        reads amount, money in/out, who, transaction ID, reference and fees from a text (pure Kotlin)
- `sms/SmsReceiver.kt`      gets new texts as they arrive (manifest receiver), adds them as pending entries, notifies
- `sms/SmsImporter.kt`      reads past texts from the inbox (30 days, 90 days or 1 year)
- `sms/Notifier.kt`         "Money in / Money out" notification that opens the review screen
- `sync/CloudSync.kt`       optional Google sign-in + Firestore sync (on only when the build has google-services.json)
- `util/`                   money formatting/parsing, dates, CSV (same columns as the web version)
- `ui/AppViewModel.kt`      all screen state and actions
- `ui/AppRoot.kt`           bottom tabs and navigation; `ui/MainActivity.kt`
- `ui/screens/`             Overview, Activity, Reports, Budgets, Settings, Review (texts to check), EditEntry
- `ui/components/`          cards, month switcher, rows, bar chart, meters

## How text reading works
- Entries from texts are saved with status `pending` and wait on the Review screen. Save adds them to totals; Skip marks
  them `dismissed` so they never come back.
- Duplicates: each text has a SHA-256 key (sender + text) with a unique index, and the transaction ID plus amount is also checked.
- Texts from ordinary phone numbers are ignored, because fake "I sent you money by mistake" texts come from them.
  Real MoMo/bank alerts come from names like MobileMoney, T-CASH or the bank's name.
- Category is suggested from the last category used for the same person/shop, or from keywords (ECG, Bolt, airtime...).
- To support a new text format: add a sample to `app/src/test/.../SmsParserTest.kt`, run `./gradlew testDebugUnitTest`,
  then adjust the patterns in `SmsParser`.

## Data
- `categories`: id, name, kind (expense/income), color, budgetMinor (monthly, same every month), sort
- `transactions`: id, type, amountMinor (pesewas), categoryId, date (yyyy-MM-dd), month (yyyy-MM), note, status
  (confirmed/pending/dismissed), source (manual/sms/import), counterparty, reference, smsSender, smsKey, smsBody,
  uid (stable id across phones, added in schema v2)
- Changing the schema: bump `version` in `AppDatabase` and add a Room migration (schemas are exported to `app/schemas/`).

## Sync across phones (Firebase)
- Room stays the copy the app reads, so it works offline and without signing in. Settings > Sync across phones signs in with Google.
- Firestore layout: `users/{uid}/transactions/{tx uid}`, `users/{uid}/categories/{id}`, `users/{uid}/meta/settings` (currency).
- Each local change is written to Firestore (queued while offline). Changes from other phones arrive through snapshot
  listeners; the newer `updatedAt` wins. The first sign-in on a phone uploads its entries once; categories already in the
  account win over this phone's defaults.
- `firestore.rules` lets each signed-in person read and write only `users/{their uid}`.
- The build turns sync on only if `app/google-services.json` exists. GitHub Actions writes it from the `GOOGLE_SERVICES_JSON`
  secret, and signs with the key from `ANDROID_KEYSTORE_BASE64` / `ANDROID_KEYSTORE_PASSWORD` (alias `xp`) when those are set.
  Never commit google-services.json or the key; `.gitignore` blocks both.

## Status
v1 (2026-12-11). Written without an Android SDK in the build environment, so the first compile happens on your
machine or in GitHub Actions. The text-reading patterns were checked against 18 sample MoMo, Telecel, AirtelTigo and bank texts.
v2: sync across phones with Firebase.
Ideas next: savings goals, recurring bills, home-screen widget.
