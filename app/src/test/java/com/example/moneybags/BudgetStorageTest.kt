package com.example.moneybags

import org.junit.Assert.*
import org.junit.Test

class BudgetStorageTest {
    @Test fun corruptSnapshotIsReadOnlyUntilExplicitArchivedReset() {
        val corrupt = "{my damaged budget"
        var raw: String? = corrupt
        var backup: String? = null
        val store = SnapshotStore({ raw }, { raw = it; true }, { backup = it; true })
        val empty = BudgetSnapshot(arrayListOf(), arrayListOf(), "0.00", "[]")
        assertFalse(store.save(empty))
        assertEquals(corrupt, raw)
        assertTrue(store.reset(empty))
        assertEquals(corrupt, backup)
        assertEquals(empty, (store.load() as BudgetLoadResult.Success).snapshot)
        assertTrue(store.save(empty.copy(unallocatedAmount = "2.00")))
        assertEquals("2.00", (store.load() as BudgetLoadResult.Success).snapshot.unallocatedAmount)
    }

    @Test fun failedArchiveNeverReplacesOriginal() {
        var raw: String? = "broken"
        val store = SnapshotStore({ raw }, { raw = it; true }, { false })
        assertFalse(store.reset(BudgetSnapshot(arrayListOf(), arrayListOf(), "0.00", "[]")))
        assertEquals("broken", raw)
    }

    @Test fun snapshotRoundTripIncludesHistoryAndEscapedNames() {
        val snapshot = BudgetSnapshot(arrayListOf("Food \"&\" ☕"), arrayListOf("12.34"), "5.00",
            """[{"type":"spending","amount":"1.20","bagName":"Food","timestamp":1234}]""")
        val decoded = BudgetCodec.load(BudgetCodec.encode(snapshot)) as BudgetLoadResult.Success
        assertEquals(snapshot.bagNames, decoded.snapshot.bagNames)
        assertEquals(snapshot.bagAmounts, decoded.snapshot.bagAmounts)
        assertEquals(snapshot.unallocatedAmount, decoded.snapshot.unallocatedAmount)
        assertEquals(org.json.JSONArray(snapshot.transactionHistoryJson).toString(), decoded.snapshot.transactionHistoryJson)
    }

    @Test fun malformedFieldsAndHistoryArePreservedInsteadOfPartiallyLoaded() {
        val invalid = listOf(
            """{"bags":[{"name":"Food","amount":"-1.00"}],"unallocatedAmount":"0.00"}""",
            """{"bags":[{"name":"Food","amount":"1.001"}],"unallocatedAmount":"0.00"}""",
            """{"bags":[{"name":"Food","amount":"1000000000.00"}],"unallocatedAmount":"0.00"}""",
            """{"bags":[{"name":"","amount":"1.00"}],"unallocatedAmount":"0.00"}""",
            """{"bags":[],"unallocatedAmount":"NaN"}""",
            """{"bags":[],"unallocatedAmount":"0.00","transactions":"broken"}""",
            """{"bags":[],"unallocatedAmount":"0.00","transactions":[{"type":"income","amount":"-1","bagName":"","timestamp":1}]}""",
            """{"bags":[],"unallocatedAmount":"0.00","transactions":[{}]}"""
        )
        invalid.forEach { original ->
            var raw: String? = original
            val store = SnapshotStore({ raw }, { raw = it; true }, { true })
            assertTrue(original, store.load() is BudgetLoadResult.Failure)
            assertFalse(store.save(BudgetSnapshot(arrayListOf(), arrayListOf(), "0.00", "[]")))
            assertEquals(original, raw)
        }
    }

    @Test fun legacySnapshotWithoutTransactionsLoadsWithoutInventingRecords() {
        val result = BudgetCodec.load("""{"bags":[],"unallocatedAmount":"0.00"}""") as BudgetLoadResult.Success
        assertEquals("[]", result.snapshot.transactionHistoryJson)
    }

    @Test fun invalidSaveDoesNotReplaceValidSnapshot() {
        var raw: String? = null
        val store = SnapshotStore({ raw }, { raw = it; true }, { true })
        val budget = BudgetSnapshot(arrayListOf("Food"), arrayListOf("1.00"), "2.00", "[]")
        assertTrue(store.save(budget))
        val original = raw
        assertThrows(IllegalArgumentException::class.java) { store.save(budget.copy(bagAmounts = arrayListOf())) }
        assertEquals(original, raw)
        assertThrows(org.json.JSONException::class.java) { store.save(budget.copy(transactionHistoryJson = "broken")) }
        assertEquals(original, raw)
    }

    @Test fun invalidOptionalUndoReferencesBlockLoadingWithoutReplacingData() {
        val spent = requireNotNull(BudgetRules.spend(
            BudgetSnapshot(arrayListOf("Food"), arrayListOf("10.00"), "0.00", "[]"), 0, "1", 1234))
        listOf<Any>(-1, 1, "0", 0.5, org.json.JSONObject.NULL).forEach { index ->
            val snapshot = org.json.JSONObject(BudgetCodec.encode(spent))
            snapshot.getJSONArray("transactions").getJSONObject(0).put("undoBagIndex", index)
            assertTrue(index.toString(), BudgetCodec.load(snapshot.toString()) is BudgetLoadResult.Failure)
        }
    }

    @Test fun persistedUndoRejectsStaleStateRepeatedSelectionAndWriteFailure() {
        var raw: String? = null
        var writable = true
        val store = SnapshotStore({ raw }, { if (writable) { raw = it; true } else false }, { true })
        val original = BudgetSnapshot(arrayListOf("Food"), arrayListOf("0.00"), "0.00", "[]")
        val added = requireNotNull(BudgetRules.income(original, "5", 1234))
        assertTrue(store.save(added))
        writable = false
        assertNull(store.undoLast(added, added.transactionHistoryJson))
        assertEquals(added, (store.load() as BudgetLoadResult.Success).snapshot)
        writable = true
        assertEquals(original, store.undoLast(added, added.transactionHistoryJson))
        assertNull(store.undoLast(added, added.transactionHistoryJson))
        val newer = requireNotNull(BudgetRules.income(added, "1", 1235))
        assertTrue(store.save(newer))
        assertNull(store.undoLast(added, added.transactionHistoryJson))
        assertEquals(newer, (store.load() as BudgetLoadResult.Success).snapshot)
        raw = "broken"
        assertNull(store.undoLast(newer, newer.transactionHistoryJson))
        assertEquals("broken", raw)
    }

    @Test fun selectedUndoPersistsOnlyChosenRecordAndRejectsRepeatAfterReload() {
        var raw: String? = null
        val store = SnapshotStore({ raw }, { raw = it; true }, { true })
        val original = BudgetSnapshot(arrayListOf("Food"), arrayListOf("20.00"), "0.00", "[]")
        val first = requireNotNull(BudgetRules.spend(original, 0, "2", 1234))
        val second = requireNotNull(BudgetRules.income(first, "5", 1235))
        assertTrue(store.save(second))
        val reversed = requireNotNull(store.undoTransaction(second, second.transactionHistoryJson, 0))
        assertEquals(listOf("20.00"), reversed.bagAmounts)
        assertEquals("5.00", reversed.unallocatedAmount)
        val reloaded = SnapshotStore({ raw }, { raw = it; true }, { true })
        assertEquals(reversed, (reloaded.load() as BudgetLoadResult.Success).snapshot)
        assertNull(reloaded.undoTransaction(second, second.transactionHistoryJson, 0))
    }

    @Test fun missingAndMalformedAreDifferent() {
        assertEquals(BudgetLoadResult.Missing, BudgetCodec.load(null))
        val raw = "{broken budget"
        val failure = BudgetCodec.load(raw)
        assertTrue("Malformed data must not be treated as a new budget", failure is BudgetLoadResult.Failure)
        assertEquals(raw, (failure as BudgetLoadResult.Failure).rawSnapshot)
    }
}
