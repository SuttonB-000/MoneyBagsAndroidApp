package com.example.moneybags

import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class UndoTransactionTest {
    private fun budget() = BudgetSnapshot(arrayListOf("Food", "Rent"), arrayListOf("20.00", "30.00"), "50.00", "[]")

    @Test fun selectedOldestIncomeLeavesIdenticalLaterTransactionsIntact() {
        val first = requireNotNull(BudgetRules.income(budget(), "5", 1234))
        val second = requireNotNull(BudgetRules.income(first, "5", 1234))
        val latest = requireNotNull(BudgetRules.spend(second, 0, "1", 1235))
        val result = requireNotNull(BudgetRules.undoTransaction(latest, latest.transactionHistoryJson, 0))
        assertEquals("55.00", result.unallocatedAmount)
        assertEquals(latest.bagAmounts, result.bagAmounts)
        val remaining = JSONArray(result.transactionHistoryJson)
        assertEquals(2, remaining.length())
        assertEquals("income", remaining.getJSONObject(0).getString("type"))
        assertEquals("spending", remaining.getJSONObject(1).getString("type"))
        assertNull(BudgetRules.undoTransaction(result, latest.transactionHistoryJson, 0))
        listOf(-1, 3, Int.MAX_VALUE).forEach {
            assertNull(BudgetRules.undoTransaction(latest, latest.transactionHistoryJson, it))
        }
    }

    @Test fun editingDifferentBagPreservesUndoButSavingOriginalBagInvalidatesIt() {
        val spent = requireNotNull(BudgetRules.spend(budget(), 0, "5", 1234))
        val editedOther = requireNotNull(BudgetRules.allocate(spent, 1, "Housing", "35"))
        val laterIncome = requireNotNull(BudgetRules.income(editedOther, "2", 1235))
        val reversed = requireNotNull(BudgetRules.undoTransaction(laterIncome, laterIncome.transactionHistoryJson, 0))
        assertEquals(listOf("20.00", "35.00"), reversed.bagAmounts)
        val savedOriginal = requireNotNull(BudgetRules.allocate(laterIncome, 0, "Food", "15"))
        assertNull(BudgetRules.undoTransaction(savedOriginal, savedOriginal.transactionHistoryJson, 0))
    }

    @Test fun selectedMiddleSpendingIsReversedWithoutRemovingLaterRecords() {
        val first = requireNotNull(BudgetRules.income(budget(), "5", 1234))
        val middle = requireNotNull(BudgetRules.spend(first, 0, "7.25", 1235))
        val latest = requireNotNull(BudgetRules.spend(middle, 1, "2", 1236))
        val result = requireNotNull(BudgetRules.undoTransaction(latest, latest.transactionHistoryJson, 1))
        assertEquals(listOf("20.00", "28.00"), result.bagAmounts)
        assertEquals("55.00", result.unallocatedAmount)
        val records = JSONArray(result.transactionHistoryJson)
        assertEquals(2, records.length())
        assertEquals(1234L, records.getJSONObject(0).getLong("timestamp"))
        assertEquals(1236L, records.getJSONObject(1).getLong("timestamp"))
        assertNull(BudgetRules.undoTransaction(result, latest.transactionHistoryJson, 1))
        assertEquals(listOf("12.75", "28.00"), latest.bagAmounts)
    }

    @Test fun spendingUndoRestoresOnlyChosenBagAndRemovesOnlyLastRecord() {
        val original = requireNotNull(BudgetRules.income(budget(), "5", 1234))
        val spent = requireNotNull(BudgetRules.spend(original, 1, "7.25", 1235))
        assertEquals(original, BudgetRules.undoLast(spent, spent.transactionHistoryJson))
    }

    @Test fun editingBagInvalidatesItsSpendingEvenIfNameAndBalanceAreRestored() {
        val spent = requireNotNull(BudgetRules.spend(budget(), 0, "5", 1234))
        val edited = requireNotNull(BudgetRules.allocate(spent, 0, "Groceries", "10"))
        val restored = requireNotNull(BudgetRules.allocate(edited, 0, "Food", "15"))
        assertNull(BudgetRules.undoLast(restored, restored.transactionHistoryJson))
        assertEquals(1, JSONArray(restored.transactionHistoryJson).length())
    }

    @Test fun deletedBagCannotBeConfusedWithAnotherSameNamedBag() {
        val duplicate = budget().copy(bagNames = arrayListOf("Food", "Food"))
        val spent = requireNotNull(BudgetRules.spend(duplicate, 0, "5", 1234))
        val deleted = requireNotNull(BudgetRules.delete(spent, 0))
        assertNull(BudgetRules.undoLast(deleted, deleted.transactionHistoryJson))
        val recreated = deleted.copy(bagNames = ArrayList(deleted.bagNames + "Food"),
            bagAmounts = ArrayList(deleted.bagAmounts + "0.00"))
        assertNull(BudgetRules.undoLast(recreated, recreated.transactionHistoryJson))
    }

    @Test fun deletingDifferentBagAdjustsReferenceWithoutChangingTransactionDetails() {
        val spent = requireNotNull(BudgetRules.spend(budget(), 1, "5", 1234))
        val deleted = requireNotNull(BudgetRules.delete(spent, 0))
        val undone = requireNotNull(BudgetRules.undoLast(deleted, deleted.transactionHistoryJson))
        assertEquals(listOf("Rent"), undone.bagNames)
        assertEquals(listOf("30.00"), undone.bagAmounts)
        assertEquals("70.00", undone.unallocatedAmount)
    }

    @Test fun emptyLegacyMalformedAndIncompleteHistoryNeverMutateBalances() {
        val records = listOf("[]", "broken", "[{}]",
            """[{"type":"spending","amount":"5.00","bagName":"Food","timestamp":1234}]""",
            """[{"type":"spending","amount":"5.00","bagName":"Food","timestamp":1234,"undoBagIndex":"0"}]""",
            """[{"type":"spending","amount":"5.00","bagName":"Food","timestamp":1234,"undoBagIndex":-1}]""",
            """[{"type":"income","amount":"0","bagName":"","timestamp":1234}]""",
            """[{"type":"income","amount":"-1","bagName":"","timestamp":1234}]""",
            """[{"type":"other","amount":"1","bagName":"","timestamp":1234}]""")
        records.forEach { history ->
            val original = budget().copy(transactionHistoryJson = history)
            assertNull(history, BudgetRules.undoLast(original, history))
            assertEquals(listOf("20.00", "30.00"), original.bagAmounts)
            assertEquals("50.00", original.unallocatedAmount)
            assertEquals(history, original.transactionHistoryJson)
        }
        val income = requireNotNull(BudgetRules.income(budget(), "5", 1234))
        assertNull(BudgetRules.undoLast(income.copy(bagAmounts = arrayListOf()), income.transactionHistoryJson))
    }

    @Test fun undoRejectsInsufficientUnallocatedAndOverflowWithoutRemovingRecord() {
        val added = requireNotNull(BudgetRules.income(budget(), "60", 1234))
        val allocated = requireNotNull(BudgetRules.allocate(added, 0, "Food", "100"))
        assertNull(BudgetRules.undoLast(allocated, allocated.transactionHistoryJson))
        val spent = requireNotNull(BudgetRules.spend(budget(), 0, "1", 1234))
        assertNull(BudgetRules.undoLast(spent.copy(bagAmounts = arrayListOf("999999999.99", "30.00")), spent.transactionHistoryJson))
    }

    @Test fun sameTimestampAndAmountDoNotAllowAStaleSelectionToUndoAnotherRecord() {
        val first = requireNotNull(BudgetRules.income(budget(), "5", 1234))
        val second = requireNotNull(BudgetRules.income(first, "5", 1234))
        assertNull(BudgetRules.undoLast(second, first.transactionHistoryJson))
        val undone = requireNotNull(BudgetRules.undoLast(second, second.transactionHistoryJson))
        assertEquals(first, undone)
        assertNull(BudgetRules.undoLast(undone, second.transactionHistoryJson))
        assertEquals(budget(), BudgetRules.undoLast(undone, undone.transactionHistoryJson))
    }

    @Test fun spendingUndoWorksAfterSavingAndLoadingAFreshStore() {
        var raw: String? = null
        val store = SnapshotStore({ raw }, { raw = it; true }, { true })
        val spent = requireNotNull(BudgetRules.spend(budget(), 0, "1.23", 1234))
        assertTrue(store.save(spent))
        val loaded = (SnapshotStore({ raw }, { raw = it; true }, { true }).load() as BudgetLoadResult.Success).snapshot
        val undone = requireNotNull(BudgetRules.undoLast(loaded, loaded.transactionHistoryJson))
        assertTrue(store.save(undone))
        assertEquals(budget(), (store.load() as BudgetLoadResult.Success).snapshot)
    }

    @Test fun incomeUndoRestoresOriginalSnapshotAndRejectsRepeatedSelection() {
        val original = budget()
        val added = requireNotNull(BudgetRules.income(original, "12.34", 1234))
        val undone = requireNotNull(BudgetRules.undoLast(added, added.transactionHistoryJson))
        assertEquals(original, undone)
        assertNull(BudgetRules.undoLast(undone, added.transactionHistoryJson))
    }
}
