# Money Bags Design Notes

## Purpose

Money Bags is a visual budgeting app. Money is organized into named categories represented by money bag artwork. The app is designed to help users divide a total into category balances without connecting to a bank account.

## Current App Structure

| Screen or component | Current implementation |
| --- | --- |
| Main | Displays example bags, balances, the overall balance, and Left to budget; supports adding income, tracking spending, and bag management. |
| Settings | Changes theme, text size, and display currency; shows About/version information. |
| Help | A scrollable, display-only activity opened from Main or Settings, with app purpose, preference explanations, bag management, and spending instructions. |
| Select Currency | A dialog opened from Settings. |
| Transaction History | A secondary activity opened from Main. Receives a transaction log through an Intent and displays income and spending entries, timestamps, and totals. |

The manifest currently declares four activities: MainActivity, SettingsActivity, HelpActivity, and TransactionHistoryActivity. MainActivity is the launcher/entry point. Settings preferences have defaults (light mode, 100% text size, USD) and are saved with SharedPreferences, so they remain selected when Settings is reopened. Currency selection is a dialog. There is no separate Budget Summary or allocation activity in the current source.

## Assignment Activity Requirements

The supplied course requirements call for a Main entry point, a Preferences activity with retained defaulted settings, a secondary activity that receives and uses data from Main through an Intent, and a display-only Help activity launched by a button in Main. Help must explain the app's purpose and how preferences affect it.

Current alignment:

- **Main:** implemented as the launcher activity.
- **Preferences:** SettingsActivity currently provides defaults and retains dark mode, text size, and currency through SharedPreferences.
- **Secondary:** implemented as TransactionHistoryActivity. Main passes the saved transaction log through an Intent; the activity shows entries and income/spending totals. This screen is display-only.
- **Help:** implemented as a display-only activity opened from Main and Settings. It explains the app purpose and how dark mode, text size, and currency preferences affect the app.

The four-activity minimum is now met. Bag names, balances, Left to budget, and transaction entries are saved together as one JSON snapshot in SharedPreferences. Settings preferences continue to use their existing SharedPreferences store.

## Money Flow

The home screen tracks an overall balance as the sum of bag balances and Left to budget:

**Overall Balance = all bag balances + Left to budget**

- **Add Income** adds a positive amount to Left to budget and the overall balance.
- Editing a bag to a higher balance moves the difference from Left to budget into that bag. The increase cannot exceed available funds.
- Editing a bag to a lower balance returns the difference to Left to budget.
- Deleting a bag returns its balance to Left to budget after confirmation.
- **Track Spending** subtracts a positive amount from a selected bag and the overall balance. The amount cannot exceed that bag's balance.
- Successful Add Income and Track Spending actions also create a transaction history entry. The history activity shows cumulative income and spending totals from the saved ledger.
- Newly created bags start with a zero balance.

Inputs are parsed as decimal amounts, limited to two fractional digits and a maximum of 999,999,999.99. Bag balance editing accepts zero or greater. Income and spending transactions require a positive amount.

## Interaction and Visual Design

- Tap the draft **+ Add Bag** tile at the end of the grid to create a bag. The existing empty-space long-press shortcut remains available; long-press a bag to edit or delete it.
- The bag artwork is the central visual metaphor. Blue header and bottom bar styling and the existing blue/green palette are retained.
- Dark mode and text size are user preferences. Currency is a display preference, not an exchange-rate conversion.
- Settings preferences and budget data are saved locally with SharedPreferences. The budget snapshot includes bag names, balances, Left to budget, and transaction history.

### Draft: Add Bag Grid Tile

The two-column bag grid now ends with a **+ Add Bag** tile. This makes bag creation easier to discover without adding another bottom-bar action or covering existing bags with a floating button. The tile is a draft for visual feedback, not a new activity.

- **Appearance:** A 140 dp-high outlined button with 16 dp rounded corners, a large plus, and an Add Bag label. Border and text colors come from the current Material theme. The plus is decorative and excluded from accessibility semantics; the button retains its text label.
- **Placement:** The tile follows all existing bags in normal grid order. It shares a row with the last bag when the bag count is odd and starts a new row when the count is even. It remains available when no bags exist. With many bags, users must scroll to reach it.
- **Creation:** A tap opens the existing Add a New Money Bag dialog. A valid name creates a zero-balance bag; the new bag appears before the tile. No new storage format or money-allocation behavior was introduced.
- **Cancellation:** Cancel closes the dialog without creating a bag or changing balances.
- **State handling:** Opening creation clears previous edit-dialog values and exits spending-bag selection. The tile cannot be selected as a spending target. The tile and empty-space long press use the same dialog-opening callback.
- **Existing controls:** Bag long-press editing/deletion, Add Income, Track Spending, and navigation remain in place.

The implementation is in `MainActivity.kt`. `AddBagTileTest.kt` adds five emulator UI tests covering creation and saved zero balances, an empty budget with dark theme and 150% text size, cancellation, leaving spending selection, reaching the tile in a long grid, and opening a fresh creation dialog after long-press editing.

**Validation:** The debug build, local unit test, lint, and connected emulator tests passed. The connected suite contained the five new UI tests and the existing package-name test. Lint reported zero errors, with existing warnings and hints remaining. A screenshot of the running app was visually checked. Independent code review found no introduced logic or security defects; explicit accessibility assertions and a dedicated empty-space long-press test remain optional coverage improvements.

**Test tooling:** The test-only Espresso dependency was updated from 3.5.1 to 3.7.0 because the older version failed on the API 37 emulator before UI assertions could run. No app runtime dependency was added. Test budget preferences use an isolated name, but Gradle removed the app installation after connected tests. The debug app was reinstalled for the preview; preservation of any pre-test emulator budget data was not verified. Future emulator tests should isolate the entire app installation, not only preference names.

### Launcher Icon

The approved launcher design uses two overlapping green bags on a deep-blue background. The bags retain the softer fabric shapes, gathered openings, subtle folds, and shading from the refined draft; the ties and bows have been removed. The grouped bags connect the icon to the app's category-based budgeting approach without using a currency-specific symbol. The editable artwork is saved in `docs/assets/moneybags-launcher.svg`.

- **Adaptive icon:** Separate background and foreground vector drawables replace the Android template artwork. The foreground includes padding to preserve the approved composition within the launcher's visible mask.
- **Themed icon:** A separate monochrome vector supplies the two bag silhouettes for launchers that support themed icons.
- **Older Android versions:** Density-specific WebP assets provide rounded-square and circular versions for API 24–25. The rounded-square version retains the draft's rounded corners. On adaptive-icon launchers, the device or launcher determines the outer shape, so the same artwork may appear circular rather than rounded-square.
- **Scope:** Only launcher artwork and related resources changed; the money bag illustration inside the app, budgeting behavior, preferences, application ID, and app version remain unchanged.

The debug build, existing local unit test, lint, and four asset checks passed. The asset checks cover the background color, preservation of the approved vector paths, monochrome resource references, and legacy image sizes/transparency. The installed adaptive icon was visually checked in the API 37 emulator's App info screen. Older-Android launcher rendering and system-themed icon rendering have not been exercised on a device.

## Future Design Work

The current SharedPreferences snapshot is a simple local persistence solution. A repository or database could be considered if the data model grows. A future summary or allocation screen should preserve the balance relationship above.

History filtering or deletion and a first-use tutorial are possible future enhancements. Currency conversion is outside the current design; changing the display currency must not silently alter stored amounts.

## Design Rationale

Money bags represent budget categories such as groceries, fuel, or vacation savings. Long-press actions avoid adding controls to every bag and keep the home screen visually simple. The draft Add Bag tile provides a visible creation action while keeping category management within the grid. Blue is used for a calm interface and green connects to the money metaphor. The current palette may be refined while preserving the established theme.
