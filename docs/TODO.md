# TODO

## Assignment Requirements and Status

### Part 3 Deliverable

The session deliverable is to add the remaining activities. The finished project must contain at least four activities with associated Intents, including all activities still missing from the project.

### Main Activity

- [x] Main is the launcher and initial activity where the user interacts with the app.

### Preferences Activity

- [x] Provide preferences with defaults on first entry.
- [x] Retain changed preferences and show the retained values when the user returns.
- [x] Current implementation: SettingsActivity persists dark mode, text size, and currency with SharedPreferences. Defaults are light mode, 100% text size, and USD.

### Secondary Activity

- [x] Add a secondary Transaction History activity tied directly to Main.
- [x] Pass the transaction records from Main through an Intent and display the income and spending entries with timestamps and totals.
- [x] Save transaction history with the budget data across fresh app launches.

### Help Activity

- [x] Add a display-only Help activity opened by a button in Main.
- [x] Explain the app's purpose and how dark mode, text size, and currency preferences affect the app.
- [x] Retain access to Help from Settings; both entry points open the same activity.

The manifest now declares four activities: MainActivity, SettingsActivity, HelpActivity, and TransactionHistoryActivity. Currency selection remains a dialog.

## App Functions

- [x] Persist money bag names and balances, Left to budget, and transaction history across fresh app launches.
- [ ] Check creating, editing, deleting, adding income, and tracking spending across fresh launches to confirm saved state remains consistent.
- [ ] Consider richer history features such as filtering or deleting entries; the initial history view lists all entries.
- [ ] Consider a short first-use walkthrough if it fits the assignment and project scope.

## Resolved Items

- [x] Tapping the amount field selects its current value for replacement when editing a bag.
- [x] The money bag name field uses a descriptive example placeholder.
- [x] The home screen hint about long-pressing empty space was removed; Help describes the gesture.
- [x] The main actions are labeled **Add Income** and **Track Spending**.

## Optional Lessons / Future Architecture

- Consider a repository if data storage grows beyond the current SharedPreferences snapshot, so screens still use one place to read and update budget data.
- Use coroutines if future storage work requires asynchronous operations.
- Identify a concrete remote-data need before adding Retrofit or another networking library.
- Consider dependency injection only if the app's dependencies become difficult to manage.
