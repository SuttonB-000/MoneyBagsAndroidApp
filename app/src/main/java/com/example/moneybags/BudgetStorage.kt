package com.example.moneybags

import android.content.Context

// Retain the snapshot structure; spending records may have an optional undoBagIndex.
// All balance, history, and undo-reference changes are saved together.
data class BudgetSnapshot(
    val bagNames: ArrayList<String>,
    val bagAmounts: ArrayList<String>,
    val unallocatedAmount: String,
    val transactionHistoryJson: String
)

object BudgetStorage {
    private const val PREFERENCES_NAME = "money_bags_budget"
    private const val BUDGET_KEY = "budget_snapshot"
    private const val RECOVERY_KEY = "budget_snapshot_before_reset"

    private fun store(context: Context): SnapshotStore {
        val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
        return SnapshotStore(
            read = { preferences.getString(BUDGET_KEY, null) },
            // apply updates SharedPreferences memory synchronously, before History can open.
            write = { raw -> preferences.edit().putString(BUDGET_KEY, raw).apply(); true },
            // Do not replace the failed snapshot unless its recovery copy is on disk.
            archive = { raw -> preferences.edit().putString(RECOVERY_KEY, raw).commit() }
        )
    }

    fun load(context: Context): BudgetLoadResult = store(context).load()
    fun save(context: Context, snapshot: BudgetSnapshot): Boolean = store(context).save(snapshot)

    fun undoTransaction(context: Context, expected: BudgetSnapshot, expectedHistory: String, transactionIndex: Int): BudgetSnapshot? =
        store(context).undoTransaction(expected, expectedHistory, transactionIndex)
    fun reset(context: Context, snapshot: BudgetSnapshot): Boolean = store(context).reset(snapshot)
}
