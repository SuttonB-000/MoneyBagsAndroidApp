package com.example.moneybags

import java.math.BigDecimal
import org.json.JSONArray
import org.json.JSONObject

/** Small pure operations. Rejected input never mutates the original snapshot. */
internal object BudgetRules {
    val maxAmount = BigDecimal("999999999.99")

    fun amount(input: String, positive: Boolean = false): BigDecimal? = input.toBigDecimalOrNull()?.takeIf {
        it.signum() >= (if (positive) 1 else 0) && it.scale() <= 2 && it <= maxAmount
    }

    fun income(budget: BudgetSnapshot, input: String, timestamp: Long): BudgetSnapshot? {
        val amount = amount(input, positive = true) ?: return null
        val remaining = budget.unallocatedAmount.toBigDecimal() + amount
        if (remaining > maxAmount) return null
        return budget.copy(unallocatedAmount = remaining.money(),
            transactionHistoryJson = transaction(budget, "income", amount, "", timestamp))
    }

    fun spend(budget: BudgetSnapshot, index: Int, input: String, timestamp: Long): BudgetSnapshot? {
        if (index !in budget.bagAmounts.indices) return null
        val amount = amount(input, positive = true) ?: return null
        val remaining = budget.bagAmounts[index].toBigDecimal() - amount
        if (remaining.signum() < 0) return null
        return budget.copy(
            bagAmounts = ArrayList(budget.bagAmounts).apply { set(index, remaining.money()) },
            transactionHistoryJson = transaction(budget, "spending", amount, budget.bagNames[index], timestamp, index)
        )
    }

    fun allocate(budget: BudgetSnapshot, index: Int, name: String, input: String): BudgetSnapshot? {
        if (index !in budget.bagAmounts.indices || name.isBlank()) return null
        val amount = amount(input) ?: return null
        val remaining = budget.unallocatedAmount.toBigDecimal() + budget.bagAmounts[index].toBigDecimal() - amount
        if (remaining.signum() < 0) return null
        return budget.copy(
            unallocatedAmount = remaining.money(),
            bagNames = ArrayList(budget.bagNames).apply { set(index, name.trim()) },
            bagAmounts = ArrayList(budget.bagAmounts).apply { set(index, amount.money()) },
            transactionHistoryJson = updateUndoReferences(budget, index, deleting = false)
        )
    }

    fun delete(budget: BudgetSnapshot, index: Int): BudgetSnapshot? {
        if (index !in budget.bagAmounts.indices) return null
        return budget.copy(
            unallocatedAmount = (budget.unallocatedAmount.toBigDecimal() + budget.bagAmounts[index].toBigDecimal()).money(),
            bagNames = ArrayList(budget.bagNames).apply { removeAt(index) },
            bagAmounts = ArrayList(budget.bagAmounts).apply { removeAt(index) },
            transactionHistoryJson = updateUndoReferences(budget, index, deleting = true)
        )
    }

    // Names are not identities: never rematch an edited/deleted bag by its name.
    private fun updateUndoReferences(budget: BudgetSnapshot, index: Int, deleting: Boolean): String {
        val history = JSONArray(budget.transactionHistoryJson)
        repeat(history.length()) { position ->
            val record = history.getJSONObject(position)
            val target = record.opt("undoBagIndex") as? Int
            if (target == index) record.remove("undoBagIndex")
            else if (deleting && target != null && target > index) record.put("undoBagIndex", target - 1)
        }
        return history.toString()
    }

    fun undoLast(budget: BudgetSnapshot, expectedHistory: String): BudgetSnapshot? = try {
        undoTransaction(budget, expectedHistory, JSONArray(expectedHistory).length() - 1)
    } catch (_: Exception) {
        null
    }

    fun undoTransaction(budget: BudgetSnapshot, expectedHistory: String, transactionIndex: Int): BudgetSnapshot? {
        if (budget.transactionHistoryJson != expectedHistory) return null
        return try {
            BudgetCodec.encode(budget) // Reject incomplete snapshots before doing any arithmetic.
            val history = JSONArray(expectedHistory)
            if (transactionIndex !in 0 until history.length()) return null
            val record = history.getJSONObject(transactionIndex)
            val amount = record.getString("amount").toBigDecimal()
            val reversed = if (record.getString("type") == "income") {
                val remaining = budget.unallocatedAmount.toBigDecimal() - amount
                if (remaining.signum() < 0) return null
                budget.copy(unallocatedAmount = remaining.money())
            } else {
                val index = record.get("undoBagIndex") as? Int ?: return null
                if (index !in budget.bagNames.indices || budget.bagNames[index] != record.getString("bagName")) return null
                val restored = budget.bagAmounts[index].toBigDecimal() + amount
                if (restored > maxAmount) return null
                budget.copy(bagAmounts = ArrayList(budget.bagAmounts).apply { set(index, restored.money()) })
            }
            history.remove(transactionIndex)
            reversed.copy(transactionHistoryJson = history.toString())
        } catch (_: Exception) {
            null
        }
    }

    private fun transaction(budget: BudgetSnapshot, type: String, amount: BigDecimal, name: String, timestamp: Long, index: Int? = null): String =
        JSONArray(budget.transactionHistoryJson).put(JSONObject()
            .put("type", type).put("amount", amount.money())
            .put("bagName", name).put("timestamp", timestamp)
            .apply { if (index != null) put("undoBagIndex", index) }).toString()

    private fun BigDecimal.money() = setScale(2).toPlainString()
}
