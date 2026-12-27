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

- **Home:** what you spent and what is left. Tap the month at the top to look at another one.
- **Moving around:** swipe left or right on the screen or along the bar at the bottom, or tap a section.
- **Dial:** tap the small button in the corner of the top card on Home or Budgets to see how much of your budget is used on a dial.
  Tap it again to go back. It shows once you have a budget.
- **Category cards:** the small button beside Budgets (on Home) or Categories (on Budgets) turns the list into square cards, each with its own dial.
- **Add an entry:** tap **+**, type the amount, choose a category, save. Money out comes off that category's budget.
  If it has no budget yet, you set one first and then the amount comes off it.
- **Edit or delete an entry:** press and hold it in Activity. (On a computer, right-click works too.)
- **Settings:** the round button at the top right of Home.
- **Read your texts (Android):** Settings > Transaction texts. Turn on reading new texts, or import past ones.
  New transactions wait on Home as **texts to check**. Tap Save to keep one, or Skip to ignore it.
- **Budgets:** the Budgets tab shows what is left in each category. Tap one to change its monthly amount, or press and hold for more.
- **Search:** the round button at the top right of Activity.
- **Account balance:** at the top of Reports, how much money you have left overall. Tap it and type what you have now.
  From then on, every new entry changes it. If it ever drifts, tap it and type the right amount again.
- **Reports:** four charts, one at a time. Tap any part of a chart to see its amount.
  - **Months:** compares 3, 6 or 12 months. **Show more** has the details and the CSV download.
  - **Categories:** where the money went.
  - **Days:** a calendar. Stronger orange means you spent more that day.
  - **Pace:** your running total against last month and your budget. Drag along it to see any day.
- **Move from web to phone:** in the web app, Settings > Your data > Copy all as CSV and save it to a file. On the phone, Settings > Import and export > Import CSV.

Everything is stored on your device. Nothing leaves it unless you turn on sync.

## Optional: sync across phones

With sync on, you sign in with Google (Settings > Sync) and your entries come back on a new phone.
It needs a Firebase project, set up once by whoever builds the app. See [android/README.md](android/README.md#set-up-sync).

## For developers

- The liquid glass look has its colours in one place per version: the top of `css/app.css`, and `ui/glass/GlassColors.kt` on Android.
- Web app: `index.html`, `css/app.css`, `js/store.js` (storage), `js/app.js` (the app), `js/insights.js` (the sums behind the charts), `js/icons.js`, `js/pages.js` (swiping between sections), `js/glass.js` (moving pill and bent glass edges). Serve the folder with any static server, e.g. `npx serve .`
- Android app: in `android/`. Every push to `android/` builds the APK on GitHub Actions and puts it on the release above.
