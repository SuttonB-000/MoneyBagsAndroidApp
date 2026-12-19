package com.example.moneybags

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*

class BudgetFlowTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val preferences get() = context.getSharedPreferences("money_bags_budget", Context.MODE_PRIVATE)
    private var original: String? = null

    private fun awaitText(text: String) {
        // Activity navigation/recreation can briefly leave no Compose root registered.
        compose.waitUntil(timeoutMillis = 5000) {
            runCatching { compose.onNodeWithText(text, substring = false).assertIsDisplayed(); true }.getOrDefault(false)
        }
    }

    @Before fun saveOriginal() {
        original = preferences.getString("budget_snapshot", null)
        preferences.edit().remove("budget_snapshot").commit()
    }
    @After fun restoreOriginal() { preferences.edit().putString("budget_snapshot", original).commit() }

    @Test fun undoIncomeSurvivesRecreationAndUpdatesHistory() {
        BudgetStorage.save(context, BudgetSnapshot(arrayListOf("Food"), arrayListOf("10.00"), "0.00", "[]"))
        ActivityScenario.launch(MainActivity::class.java).use { home ->
            compose.onNodeWithText("Add Income").performClick()
            compose.onNode(hasSetTextAction()).performTextInput("12.34")
            compose.onNodeWithText("Add", substring = false).performClick()
            home.recreate()
            awaitText("Add Income")
            compose.onNodeWithText("Undo last transaction").assertDoesNotExist()
            compose.onNodeWithText("History", substring = false).performClick()
            awaitText("Undo last transaction")
            compose.onNodeWithText("Undo last transaction").performClick()
            compose.onNodeWithText("Reverse and delete", substring = false).performClick()
            awaitText("Transaction undone.")
            val saved = (BudgetStorage.load(context) as BudgetLoadResult.Success).snapshot
            assertEquals("0.00", saved.unallocatedAmount)
            assertEquals(listOf("10.00"), saved.bagAmounts)
            assertEquals(0, JSONArray(saved.transactionHistoryJson).length())
            awaitText("No income or spending has been recorded yet.")
            compose.onNodeWithText("Back", substring = false).performClick()
            awaitText("Left to budget: ${AppPreferences.getCurrency(context).formatter().format(java.math.BigDecimal("0.00"))}")
            // A subsequent operation must use the refreshed balance, not the pre-undo snapshot.
            compose.onNodeWithText("Add Income").performClick()
            compose.onNode(hasSetTextAction()).performTextInput("1")
            compose.onNodeWithText("Add", substring = false).performClick()
            assertEquals("1.00", (BudgetStorage.load(context) as BudgetLoadResult.Success).snapshot.unallocatedAmount)
        }
    }

    @Test fun historyRecreationCancelsPendingDeletionAndKeepsCompletedDeletion() {
        val original = requireNotNull(BudgetRules.income(
            BudgetSnapshot(arrayListOf("Food"), arrayListOf("10.00"), "0.00", "[]"), "5", 1234))
        BudgetStorage.save(context, original)
        ActivityScenario.launch(TransactionHistoryActivity::class.java).use { history ->
            compose.onNodeWithContentDescription("Delete transaction 1:", substring = true).performClick()
            compose.onNodeWithText("Delete transaction?", substring = false).assertIsDisplayed()
            history.recreate()
            awaitText("Undo last transaction")
            compose.onNodeWithText("Delete transaction?", substring = false).assertDoesNotExist()
            assertEquals(original, (BudgetStorage.load(context) as BudgetLoadResult.Success).snapshot)
            compose.onNodeWithContentDescription("Delete transaction 1:", substring = true).performClick()
            compose.onNodeWithText("Reverse and delete", substring = false).performClick()
            history.recreate()
            awaitText("No income or spending has been recorded yet.")
            assertEquals("0.00", (BudgetStorage.load(context) as BudgetLoadResult.Success).snapshot.unallocatedAmount)
        }
    }

    @Test fun homeResumeKeepsUnchangedDraftButDiscardsSelectionAfterExternalBudgetChange() {
        val original = BudgetSnapshot(arrayListOf("Food"), arrayListOf("10.00"), "5.00", "[]")
        BudgetStorage.save(context, original)
        ActivityScenario.launch(MainActivity::class.java).use { home ->
            compose.onNodeWithText("Food").performClick()
            compose.onNodeWithText("Edit Money Bag").assertIsDisplayed()
            home.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            home.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            awaitText("Edit Money Bag")
            home.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            BudgetStorage.save(context, requireNotNull(BudgetRules.delete(original, 0)))
            home.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            awaitText("Left to budget: ${AppPreferences.getCurrency(context).formatter().format(java.math.BigDecimal("15.00"))}")
            compose.onNodeWithText("Edit Money Bag").assertDoesNotExist()
        }
    }

    @Test fun recreatedHomeRejectsRestoredSelectionForDeletedBag() {
        val original = BudgetSnapshot(arrayListOf("Food", "Rent"), arrayListOf("10.00", "30.00"), "5.00", "[]")
        BudgetStorage.save(context, original)
        ActivityScenario.launch(MainActivity::class.java).use { home ->
            compose.onNodeWithText("Rent").performClick()
            compose.onNodeWithText("Edit Money Bag").assertIsDisplayed()
            home.moveToState(androidx.lifecycle.Lifecycle.State.CREATED)
            BudgetStorage.save(context, requireNotNull(BudgetRules.delete(original, 1)))
            home.recreate()
            home.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED)
            awaitText("Left to budget: ${AppPreferences.getCurrency(context).formatter().format(java.math.BigDecimal("35.00"))}")
            compose.onNodeWithText("Edit Money Bag").assertDoesNotExist()
        }
    }

    @Test fun immediateHistoryUsesPersistedTransactionAndHomeSurvivesRecreation() {
        BudgetStorage.save(context, BudgetSnapshot(arrayListOf("Food"), arrayListOf("10.00"), "0.00", "[]"))
        ActivityScenario.launch(MainActivity::class.java).use { home ->
            compose.onNodeWithText("Add Income").performClick()
            compose.onNode(hasSetTextAction()).performTextInput("12.34")
            compose.onNodeWithText("Add", substring = false).performClick()
            compose.onNodeWithText("History", substring = false).performClick()
            awaitText("Total income: ${AppPreferences.getCurrency(context).formatter().format(java.math.BigDecimal("12.34"))}")
            compose.onNodeWithText("Back", substring = false).performClick()
            awaitText("Left to budget: ${AppPreferences.getCurrency(context).formatter().format(java.math.BigDecimal("12.34"))}")
            compose.onNodeWithText("Track Spending").performClick()
            compose.onNodeWithText("Food").performClick()
            compose.onNode(hasSetTextAction()).performTextInput("2.50")
            compose.onNodeWithText("Subtract", substring = false).performClick()
            compose.onNodeWithText("History", substring = false).performClick()
            awaitText("Total spending: ${AppPreferences.getCurrency(context).formatter().format(java.math.BigDecimal("2.50"))}")
            compose.onNodeWithText("Spending · Food").assertIsDisplayed()
            compose.onNodeWithText("Back", substring = false).performClick()
            awaitText("Left to budget: ${AppPreferences.getCurrency(context).formatter().format(java.math.BigDecimal("12.34"))}")
            home.recreate()
            awaitText("Left to budget: ${AppPreferences.getCurrency(context).formatter().format(java.math.BigDecimal("12.34"))}")
            val saved = (BudgetStorage.load(context) as BudgetLoadResult.Success).snapshot
            assertEquals("12.34", saved.unallocatedAmount)
            assertEquals(listOf("7.50"), saved.bagAmounts)
            assertEquals(2, JSONArray(saved.transactionHistoryJson).length())
        }
    }

    @Test fun historyLoadsLargeSnapshotWithoutExtrasAndSurvivesRecreation() {
        val history = JSONArray()
        repeat(2000) { index -> history.put(JSONObject().put("type", "spending").put("amount", "1.00")
            .put("bagName", "Bag $index").put("timestamp", 1234L + index)) }
        BudgetStorage.save(context, BudgetSnapshot(arrayListOf(), arrayListOf(), "0.00", history.toString()))
        val intent = Intent(context, TransactionHistoryActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        assertNull(intent.extras)
        ActivityScenario.launch<TransactionHistoryActivity>(intent).use { activity ->
            awaitText("Total spending: ${AppPreferences.getCurrency(context).formatter().format(java.math.BigDecimal("2000.00"))}")
            compose.onNodeWithText("Spending · Bag 1999").assertIsDisplayed()
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(2000)
            compose.onNodeWithText("Spending · Bag 0").assertIsDisplayed()
            activity.recreate()
            awaitText("History")
            val scroll = compose.onNode(hasScrollToIndexAction()).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange].value()
            assertTrue("History scroll position after recreation: $scroll", scroll > 1900f)
            compose.onNode(hasScrollToIndexAction()).performScrollToIndex(2000)
            compose.onNodeWithText("Spending · Bag 0").assertIsDisplayed()
        }
    }
}
