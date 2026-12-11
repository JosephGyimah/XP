# XP – Expense tracker

A simple expense tracker that runs in the browser. No build step and no dependencies: open `index.html` and it works.

## Features

- Add, edit and delete expenses and income (with undo on delete)
- Categories with colours (add, rename, recolour, remove)
- Monthly budgets per category
- Overview with a budget gauge, today's spending pace, by-category bars and a daily chart
- Activity list with search and filters, and a month switcher
- Reports comparing 1, 3, 6 or 12 months, with CSV download
- Currency setting (GHS by default) and copy all entries as CSV

## Run it

Open `index.html` in a browser, or serve the folder with any static server:

```
npx serve .
```

When run on its own, entries are saved in the browser (localStorage key `expense-tracker.v1`).

## Project layout

```
index.html     markup for all views (overview, activity, reports, budgets, settings) and the add/edit sheet
css/app.css    styles; theme variables are at the top
js/store.js    storage layer: LocalStore (browser) and DbStore (cloud), same interface
js/app.js      the app: helpers, config, state, views, add/edit sheet, events, boot
```

An Android version will go in `android/`.

## Data

Each entry looks like:

```
{ id, type: 'expense' | 'income', amount, cat, date: 'YYYY-MM-DD', month: 'YYYY-MM', note, created, updated }
```

Settings hold the currency and the list of categories. Budgets are stored per category and apply to every month.

## Adding a feature

- New view: add a section in `index.html`, a render function in `js/app.js`, and its route name in `route()` and `renderNav()`.
- New stored list: add the methods to both stores in `js/store.js`.
