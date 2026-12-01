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

The manifest currently declares three activities: MainActivity, SettingsActivity, and HelpActivity. MainActivity is the launcher/entry point. Settings preferences have defaults (light mode, 100% text size, USD) and are saved with SharedPreferences, so they remain selected when Settings is reopened. Currency selection is a dialog. There is no Budget Summary or separate allocation activity in the current source.

## Assignment Activity Requirements

The supplied course requirements call for a Main entry point, a Preferences activity with retained defaulted settings, a secondary activity that receives and uses data from Main through an Intent, and a display-only Help activity launched by a button in Main. Help must explain the app's purpose and how preferences affect it.

Current alignment:

- **Main:** implemented as the launcher activity.
- **Preferences:** SettingsActivity currently provides defaults and retains dark mode, text size, and currency through SharedPreferences.
- **Secondary:** not implemented. A Budget Summary is a proposed fit; it should receive the current balance information from Main through an Intent and use it to display the overall balance, Left to budget, and bag balances.
- **Help:** implemented as a display-only activity opened from Main and Settings. It explains the app purpose and how dark mode, text size, and currency preferences affect the app.

The secondary activity is the remaining missing activity for the minimum of four. It should receive current balance information from Main through an Intent and use that data in its display.

## Money Flow

The home screen tracks an overall balance as the sum of bag balances and Left to budget:

**Overall Balance = all bag balances + Left to budget**

- **Add Income** adds a positive amount to Left to budget and the overall balance.
- Editing a bag to a higher balance moves the difference from Left to budget into that bag. The increase cannot exceed available funds.
- Editing a bag to a lower balance returns the difference to Left to budget.
- Deleting a bag returns its balance to Left to budget after confirmation.
- **Track Spending** subtracts a positive amount from a selected bag and the overall balance. The amount cannot exceed that bag's balance.
- Newly created bags start with a zero balance.

Inputs are parsed as decimal amounts, limited to two fractional digits and a maximum of 999,999,999.99. Bag balance editing accepts zero or greater. Income and spending transactions require a positive amount.

## Interaction and Visual Design

- Long-press an empty area below the bags to create a bag; long-press a bag to edit or delete it.
- The bag artwork is the central visual metaphor. Blue header and bottom bar styling and the existing blue/green palette are retained.
- Dark mode and text size are user preferences. Currency is a display preference, not an exchange-rate conversion.
- Settings preferences are saved with SharedPreferences. Bag names, bag balances, and Left to budget are Compose screen state and are not saved for a fresh app launch.

## Future Design Work

Persistence for bags and Left to budget remains an open feature. A repository and persistent store could centralize access if the project proceeds with that feature, but neither is currently implemented. A separate Budget Summary screen/activity and a separate Help activity appear in the project TODO; confirm they are required by the assignment before implementing them. Any future summary should reflect current balances, and any allocation flow must preserve the balance relationship above.

Spending history and a tutorial are possible future enhancements. Currency conversion is outside the current design; changing the display currency must not silently alter stored amounts.

## Design Rationale

Money bags represent budget categories such as groceries, fuel, or vacation savings. Long-press actions avoid adding controls to every bag and keep the home screen visually simple. Blue is used for a calm interface and green connects to the money metaphor. The current palette may be refined while preserving the established theme.
