package com.example.moneybags

import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

class BudgetRulesTest {
    private fun budget() = BudgetSnapshot(arrayListOf("Food", "Rent"), arrayListOf("20.00", "30.00"), "50.00", "[]")
    private fun total(b: BudgetSnapshot) = b.bagAmounts.fold(b.unallocatedAmount.toBigDecimal()) { sum, n -> sum + n.toBigDecimal() }

    @Test fun spendingReducesChosenBagAndOverallAndRejectsInsufficientFunds() {
        val original = budget()
        assertNull(BudgetRules.spend(original, 0, "20.01", 1234))
        val result = requireNotNull(BudgetRules.spend(original, 0, "7.25", 1234))
        assertEquals(listOf("12.75", "30.00"), result.bagAmounts)
        assertEquals("50.00", result.unallocatedAmount)
        assertEquals(BigDecimal("92.75"), total(result))
        val record = JSONArray(result.transactionHistoryJson).getJSONObject(0)
        assertEquals("spending", record.getString("type"))
        assertEquals("Food", record.getString("bagName"))
        assertEquals("7.25", record.getString("amount"))
        assertEquals(1234L, record.getLong("timestamp"))
        assertEquals(listOf("20.00", "30.00"), original.bagAmounts)
        assertEquals("0.00", requireNotNull(BudgetRules.spend(original, 0, "20", 1234)).bagAmounts[0])
    }

    @Test fun allocationTransfersFundsWithoutChangingOverallOrHistory() {
        val original = budget()
        assertNull(BudgetRules.allocate(original, 0, "Food", "70.01"))
        val result = requireNotNull(BudgetRules.allocate(original, 0, " Groceries ", "70"))
        assertEquals("0.00", result.unallocatedAmount)
        assertEquals("70.00", result.bagAmounts[0])
        assertEquals("Groceries", result.bagNames[0])
        assertEquals(total(original), total(result))
        val decreased = requireNotNull(BudgetRules.allocate(result, 0, "Food", "0"))
        assertEquals("70.00", decreased.unallocatedAmount)
        assertEquals(total(original), total(decreased))
        assertEquals(original.transactionHistoryJson, result.transactionHistoryJson)
        assertEquals("20.00", original.bagAmounts[0])
    }

    @Test fun deletionReturnsBalanceToUnallocatedAndPreservesOverallAndHistory() {
        val original = requireNotNull(BudgetRules.income(budget(), "1", 1234))
        val result = requireNotNull(BudgetRules.delete(original, 0))
        assertEquals(listOf("Rent"), result.bagNames)
        assertEquals(listOf("30.00"), result.bagAmounts)
        assertEquals("71.00", result.unallocatedAmount)
        assertEquals(total(original), total(result))
        assertEquals(original.transactionHistoryJson, result.transactionHistoryJson)
        assertEquals(2, original.bagNames.size)
    }

    @Test fun invalidInputsDoNotChangeBudget() {
        val original = budget()
        listOf("", " ", "nope", "NaN", "-1", "0", "0.001", "1000000000", "1.000").forEach {
            assertNull(it, BudgetRules.income(original, it, 1234))
            assertNull(it, BudgetRules.spend(original, 0, it, 1234))
        }
        listOf("", "-1", "1.001", "1000000000").forEach {
            assertNull(BudgetRules.allocate(original, 0, "Food", it))
        }
        assertNull(BudgetRules.allocate(original, 0, "  ", "1"))
        assertNull(BudgetRules.spend(original, -1, "1", 1234))
        assertNull(BudgetRules.allocate(original, 2, "Food", "1"))
        assertNull(BudgetRules.delete(original, 2))
        assertNull(BudgetRules.income(original.copy(unallocatedAmount = "999999999.99"), "0.01", 1234))
        assertEquals("[]", original.transactionHistoryJson)
        assertEquals(BigDecimal("100.00"), total(original))
    }

    @Test fun incomeAddsOnlyToUnallocatedAndRecordsTimestamp() {
        val original = budget()
        val result = requireNotNull(BudgetRules.income(original, "12.34", 1234))
        assertEquals("62.34", result.unallocatedAmount)
        assertEquals(original.bagAmounts, result.bagAmounts)
        assertEquals(BigDecimal("112.34"), total(result))
        val record = JSONArray(result.transactionHistoryJson).getJSONObject(0)
        assertEquals("income", record.getString("type"))
        assertEquals("12.34", record.getString("amount"))
        assertEquals(1234L, record.getLong("timestamp"))
        assertEquals("50.00", original.unallocatedAmount)
    }
}
