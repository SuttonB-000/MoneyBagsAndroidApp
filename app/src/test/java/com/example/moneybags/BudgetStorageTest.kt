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

    @Test fun missingAndMalformedAreDifferent() {
        assertEquals(BudgetLoadResult.Missing, BudgetCodec.load(null))
        val raw = "{broken budget"
        val failure = BudgetCodec.load(raw)
        assertTrue("Malformed data must not be treated as a new budget", failure is BudgetLoadResult.Failure)
        assertEquals(raw, (failure as BudgetLoadResult.Failure).rawSnapshot)
    }
}
