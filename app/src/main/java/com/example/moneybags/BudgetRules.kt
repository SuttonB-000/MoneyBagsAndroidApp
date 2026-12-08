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
            transactionHistoryJson = transaction(budget, "spending", amount, budget.bagNames[index], timestamp)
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
            bagAmounts = ArrayList(budget.bagAmounts).apply { set(index, amount.money()) }
        )
    }

    fun delete(budget: BudgetSnapshot, index: Int): BudgetSnapshot? {
        if (index !in budget.bagAmounts.indices) return null
        return budget.copy(
            unallocatedAmount = (budget.unallocatedAmount.toBigDecimal() + budget.bagAmounts[index].toBigDecimal()).money(),
            bagNames = ArrayList(budget.bagNames).apply { removeAt(index) },
            bagAmounts = ArrayList(budget.bagAmounts).apply { removeAt(index) }
        )
    }

    private fun transaction(budget: BudgetSnapshot, type: String, amount: BigDecimal, name: String, timestamp: Long): String =
        JSONArray(budget.transactionHistoryJson).put(JSONObject()
            .put("type", type).put("amount", amount.money())
            .put("bagName", name).put("timestamp", timestamp)).toString()

    private fun BigDecimal.money() = setScale(2).toPlainString()
}
