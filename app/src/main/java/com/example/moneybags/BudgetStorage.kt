package com.example.moneybags

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class BudgetSnapshot(
    val bagNames: ArrayList<String>,
    val bagAmounts: ArrayList<String>,
    val unallocatedAmount: String,
    val transactionHistoryJson: String
)

object BudgetStorage {
    private const val PREFERENCES_NAME = "money_bags_budget"
    private const val BUDGET_KEY = "budget_snapshot"

    fun load(context: Context): BudgetSnapshot? {
        val savedJson = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .getString(BUDGET_KEY, null) ?: return null

        return try {
            val saved = JSONObject(savedJson)
            val savedBags = saved.getJSONArray("bags")
            val names = ArrayList<String>(savedBags.length())
            val amounts = ArrayList<String>(savedBags.length())

            for (index in 0 until savedBags.length()) {
                val bag = savedBags.getJSONObject(index)
                val name = bag.getString("name")
                val amount = bag.getString("amount")
                if (name.isBlank() || amount.toBigDecimalOrNull() == null) return null
                names.add(name)
                amounts.add(amount)
            }

            val unallocated = saved.getString("unallocatedAmount")
            if (unallocated.toBigDecimalOrNull() == null) return null

            val history = saved.optJSONArray("transactions")?.toString() ?: "[]"
            BudgetSnapshot(names, amounts, unallocated, history)
        } catch (_: Exception) {
            null
        }
    }

    fun save(context: Context, snapshot: BudgetSnapshot) {
        val bags = JSONArray()
        snapshot.bagNames.indices.forEach { index ->
            bags.put(
                JSONObject()
                    .put("name", snapshot.bagNames[index])
                    .put("amount", snapshot.bagAmounts[index])
            )
        }

        val transactions = try {
            JSONArray(snapshot.transactionHistoryJson)
        } catch (_: Exception) {
            JSONArray()
        }

        val saved = JSONObject()
            .put("bags", bags)
            .put("unallocatedAmount", snapshot.unallocatedAmount)
            .put("transactions", transactions)

        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(BUDGET_KEY, saved.toString())
            .apply()
    }
}
