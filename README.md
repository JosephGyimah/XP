# XP – Expense tracker

Track what you spend and earn, set monthly budgets, and see where your money goes.
There are two versions:

- **Web app** – runs in any browser. Open `index.html` (no install, no build).
- **Android app** – the same app on your phone, and it can read your Mobile Money and bank texts so you don't have to type every payment.

## Get the Android app

1. On your phone, open the [latest release](https://github.com/JosephGyimah/XP/releases/tag/android-latest) and download `expense-tracker.apk`.
2. Open the file. If Android asks, allow installs from your browser or Files app.
3. Open **Expense Tracker**.

## Using it

- **Add an entry:** tap **+**, pick expense or income, type the amount, choose a category, save.
- **Settings:** the round button at the top right.
- **Read your texts (Android):** Settings > Transaction texts. Turn on reading new texts, or import past ones.
  New transactions wait on the **Review** screen. Tap Save to keep one, or Skip to ignore it.
- **Budgets:** the Budgets tab. Set a monthly amount per category.
- **Reports:** compare the last 1, 3, 6 or 12 months. Save everything as CSV from Settings.
- **Move from web to phone:** in the web app, Settings > Copy all as CSV and save it to a file. On the phone, Settings > Import CSV.

Everything is stored on your device. Nothing leaves it unless you turn on sync.

## Optional: sync across phones

With sync on, you sign in with Google (Settings > Sync across phones) and your entries come back on a new phone.
It needs a Firebase project, set up once by whoever builds the app. See [android/README.md](android/README.md#set-up-sync).

## For developers

- The liquid glass look has its colours in one place per version: the top of `css/app.css`, and `ui/glass/GlassColors.kt` on Android.
- Web app: `index.html`, `css/app.css`, `js/store.js` (storage), `js/app.js` (the app), `js/icons.js`, `js/glass.js` (moving pill and bent glass edges). Serve the folder with any static server, e.g. `npx serve .`
- Android app: in `android/`. Every push to `android/` builds the APK on GitHub Actions and puts it on the release above.
