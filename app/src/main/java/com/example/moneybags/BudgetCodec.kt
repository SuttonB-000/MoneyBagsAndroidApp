package com.example.moneybags

import org.json.JSONArray
import org.json.JSONObject

sealed interface BudgetLoadResult {
    data object Missing : BudgetLoadResult
    data class Success(val snapshot: BudgetSnapshot) : BudgetLoadResult
    data class Failure(val rawSnapshot: String?, val reason: String) : BudgetLoadResult
}

internal object BudgetCodec {
    fun load(raw: String?): BudgetLoadResult {
        if (raw == null) return BudgetLoadResult.Missing
        return try {
            val saved = JSONObject(raw)
            val bags = saved.getJSONArray("bags")
            val names = arrayListOf<String>()
            val amounts = arrayListOf<String>()
            repeat(bags.length()) { index ->
                val bag = bags.getJSONObject(index)
                val name = bag.get("name") as String
                val amount = bag.get("amount") as String
                require(name.isNotBlank())
                requireNotNull(BudgetRules.amount(amount))
                names.add(name)
                amounts.add(amount)
            }
            val unallocated = saved.get("unallocatedAmount") as String
            requireValidAmount(unallocated)
            // Older snapshots may omit history; a present but invalid history is not discarded.
            val history = if (saved.has("transactions")) saved.getJSONArray("transactions") else JSONArray()
            repeat(history.length()) { index ->
                val transaction = history.getJSONObject(index)
                require(transaction.getString("type") in listOf("income", "spending"))
                val amount = transaction.get("amount") as String
                requireNotNull(BudgetRules.amount(amount, positive = true))
                require(transaction.get("bagName") is String)
                require(transaction.getLong("timestamp") > 0)
                // Legacy records have no reference. Never infer one from a possibly reused name.
                if (transaction.has("undoBagIndex")) {
                    val target = transaction.get("undoBagIndex") as? Int
                    require(transaction.getString("type") == "spending")
                    require(target != null && target in names.indices)
                    require(names[target] == transaction.getString("bagName"))
                }
            }
            BudgetLoadResult.Success(BudgetSnapshot(names, amounts, unallocated, history.toString()))
        } catch (error: Exception) {
            BudgetLoadResult.Failure(raw, error.message ?: "Invalid budget snapshot")
        }
    }

    fun encode(snapshot: BudgetSnapshot): String {
        require(snapshot.bagNames.size == snapshot.bagAmounts.size)
        val bags = JSONArray()
        snapshot.bagNames.indices.forEach { index ->
            bags.put(JSONObject().put("name", snapshot.bagNames[index]).put("amount", snapshot.bagAmounts[index]))
        }
        val encoded = JSONObject().put("bags", bags)
            .put("unallocatedAmount", snapshot.unallocatedAmount)
            .put("transactions", JSONArray(snapshot.transactionHistoryJson)).toString()
        require(load(encoded) is BudgetLoadResult.Success) { "Invalid budget snapshot" }
        return encoded
    }

    private fun requireValidAmount(text: String) {
        val amount = requireNotNull(text.toBigDecimalOrNull())
        require(amount.signum() >= 0 && amount.scale() <= 2)
    }
}
