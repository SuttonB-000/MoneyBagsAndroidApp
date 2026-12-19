# Money Bags – Money Manager

## Overview

Money Bags is an Android budgeting app for organizing money into named categories called money bags. The home screen shows each bag, its balance, the overall balance, and the amount left to budget.

## Features

- Create bags for categories such as groceries or savings. New bags start at zero.
- Tap the **Add Bag** tile, or press and hold an empty area below the bags, to create a bag. Press and hold an existing bag to edit or delete it.
- Add income to **Left to budget** with **Add Income**.
- Record spending by choosing **Track Spending**, tapping a bag, and entering an amount.
- Open **History** to review recorded income and spending, including totals and timestamps.
- Inside **History**, use **Undo last transaction** for the newest record or the red X beside any record to reverse and delete that specific transaction, including after reopening the app.
- Edit a bag's balance. An increase uses funds from **Left to budget**; a decrease returns funds there. The edit dialog previews the resulting amount left to budget and prevents increasing a bag beyond the available funds.
- Deleting a bag requires confirmation and returns its balance to **Left to budget**.
- Open Help from the home screen or Settings for app instructions and preference explanations.
- Use Settings to change dark mode, text size, and the displayed currency. Settings also shows the app version.

## How to Use

### Create and manage bags

Tap the **Add Bag** tile, or press and hold empty space below the bags, to add one. Enter a name and choose **Add Bag**. To edit or delete a bag, press and hold it. Deletion requires confirmation.

### Add income and track spending

Choose **Add Income** and enter a positive amount to add it to **Left to budget** and the overall balance. To record spending, choose **Track Spending**, tap the relevant bag, enter a positive amount no greater than its balance, and choose **Subtract**. Spending reduces both that bag's balance and the overall balance.

### Manage the budgeted amounts

Edit a bag's balance to move money between it and **Left to budget**. Increasing a bag's balance cannot use more than the amount available to budget. Deleting a bag returns its balance to **Left to budget**.

### Review activity

Choose **History** on the home screen to view saved income and spending records, with timestamps and totals.

Inside **History**, choose **Undo last transaction** to review the newest record, or tap the red X beside any record to select that specific transaction. Review its details and confirm **Reverse and delete**. Income reversal subtracts the original amount from **Left to budget**; spending reversal returns the original amount to its bag. Only the selected record is removed; later transactions are kept and are not replayed. History totals update immediately, and the home-screen balances refresh when you return. Cancel leaves everything unchanged.

Income undo requires enough **Left to budget**. Saving an edit to a bag or deleting it prevents undoing its earlier spending records, even if the bag is later recreated with the same name. Older spending records saved before undo was added have no reliable bag reference and cannot be undone. Unsafe undo attempts leave balances and history unchanged; the dialog explains the restrictions.

### Change settings

Open **Help** from the home screen for instructions about the app and its preferences. Open **Settings** to change dark mode, text size, or display currency; **About** shows the app version.

## Built With

- Kotlin
- Jetpack Compose and Material 3
- SharedPreferences for appearance and currency preferences, budget balances, and transaction history
- Gradle

## Getting Started

Open the `MoneyBags` project in Android Studio, sync Gradle, then run the `app` configuration on an Android device or emulator. The minimum supported Android version is Android 7.0 (API 24).

## Version

The build configuration sets the app version to **0.1.1**.

## Current Limitations

- Budget data and transaction history are stored locally on the device; they do not sync across devices and cannot be exported.
- If a saved budget cannot be read, editing is blocked instead of replacing it. Use **Retry** after restoring the snapshot, or confirm **Reset budget** to start again. A reset keeps the unreadable snapshot as a local recovery copy; there is no in-app repair/export tool.
- Changing currency changes display formatting only. It does not convert stored amounts using exchange rates.
- The app has four Android activities: Main, Settings, Help, and Transaction History. Currency selection remains a dialog.
