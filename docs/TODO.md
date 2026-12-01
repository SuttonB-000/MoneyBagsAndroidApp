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

- [ ] Add a secondary activity tied directly to Main, bringing the app to at least four activities when combined with Main, Preferences, and Help.
- [ ] Pass information from Main to the secondary activity with an Intent and use that information there. The proposed Budget Summary should display the overall balance, Left to budget, and each bag's balance.
- [ ] Decide how updates made in the secondary activity will be reflected when returning to Main.

### Help Activity

- [x] Add a display-only Help activity opened by a button in Main.
- [x] Explain the app's purpose and how dark mode, text size, and currency preferences affect the app.
- [x] Retain access to Help from Settings; both entry points open the same activity.

The manifest now declares MainActivity, SettingsActivity, and HelpActivity. Currency selection remains a dialog.

## App Functions

- [ ] Persist money bag names and balances, plus Left to budget, across fresh app launches.
- [ ] After persistence is implemented, check creating, editing, deleting, adding income, and tracking spending against the saved state.
- [ ] Consider spending history as a future enhancement; spending currently updates balances without recording transactions.
- [ ] Consider a short first-use walkthrough if it fits the assignment and project scope.

## Resolved Items

- [x] Tapping the amount field selects its current value for replacement when editing a bag.
- [x] The money bag name field uses a descriptive example placeholder.
- [x] The home screen hint about long-pressing empty space was removed; Help describes the gesture.
- [x] The main actions are labeled **Add Income** and **Track Spending**.

## Optional Lessons / Future Architecture

- Consider a repository if persistence is added, so screens use one place to read and update bag data.
- Use coroutines if a future persistence implementation requires asynchronous work.
- Identify a concrete remote-data need before adding Retrofit or another networking library.
- Consider dependency injection only if the app's dependencies become difficult to manage.
