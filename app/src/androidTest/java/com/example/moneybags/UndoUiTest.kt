package com.example.moneybags

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.graphics.Color
import com.example.moneybags.ui.theme.DeepBlue
import com.example.moneybags.ui.theme.SoftNeutral
import com.example.moneybags.ui.theme.MoneyBagsTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class UndoUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val stores = mutableSetOf<String>()
    private val testContext by lazy {
        object : ContextWrapper(compose.activity) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                val isolated = "undo_ui_test_$name"
                stores.add(isolated)
                return super.getSharedPreferences(isolated, mode)
            }
        }
    }
    private fun budget() = BudgetSnapshot(arrayListOf("Food"), arrayListOf("20.00"), "5.00", "[]")
    private fun saved() = (BudgetStorage.load(testContext) as BudgetLoadResult.Success).snapshot

    @After fun clearTestData() {
        stores.forEach { compose.activity.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
    }

    private fun showHistory(snapshot: BudgetSnapshot, dark: Boolean) {
        BudgetStorage.save(testContext, snapshot)
        compose.setContent {
            var current by remember { mutableStateOf(snapshot) }
            MoneyBagsTheme(darkTheme = dark, textScale = 1.5f) {
                TransactionHistoryScreen(
                    snapshot = current, loadFailed = false, currency = AppCurrency.USD, onBack = {},
                    onUndo = { expected, index ->
                        val updated = BudgetStorage.undoTransaction(testContext, expected, expected.transactionHistoryJson, index)
                        current = saved()
                        updated != null
                    }
                )
            }
        }
    }

    private fun spendingUndo(dark: Boolean) {
        val original = budget()
        val spent = requireNotNull(BudgetRules.spend(original, 0, "2.50", 1234))
        showHistory(spent, dark)
        compose.onNodeWithContentDescription("Delete transaction 1:", substring = true).assertIsDisplayed().performClick()
        compose.onNodeWithText("Undo spending of", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(listOf("17.50"), saved().bagAmounts) }
        compose.onNodeWithText("Undo last transaction").performClick()
        compose.onNodeWithText("Reverse and delete", substring = false).assertIsDisplayed().performClick()
        compose.onNodeWithText("Transaction undone.").assertIsDisplayed()
        compose.onNodeWithText("Undo last transaction").assertIsNotEnabled()
        compose.runOnIdle { assertEquals(original, saved()) }
    }

    private fun assertTextColor(text: String, color: Color) {
        compose.onNodeWithText(text, substring = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { action ->
            val results = mutableListOf<TextLayoutResult>()
            assertTrue(action(results))
            assertEquals("Text color for $text", color, results.single().layoutInput.style.color)
        }
    }

    private fun confirmationColors(dark: Boolean) {
        val spent = requireNotNull(BudgetRules.spend(budget(), 0, "2.50", 1234))
        showHistory(spent, dark)
        compose.onNodeWithContentDescription("Delete transaction 1:", substring = true).performClick()
        val expected = if (dark) SoftNeutral else DeepBlue
        assertTextColor("Delete transaction?", expected)
        assertTextColor("Undo spending of", expected)
        assertTextColor("This reverses the selected transaction", expected)
        assertTextColor("Cancel", expected)
    }

    @Test fun confirmationTextUsesReadableLightThemeColors() = confirmationColors(false)
    @Test fun confirmationTextUsesReadableDarkThemeColors() = confirmationColors(true)

    @Test fun spendingUndoInLightThemeAtLargeText() = spendingUndo(false)
    @Test fun spendingUndoInDarkThemeAtLargeText() = spendingUndo(true)

    @Test fun deletedBagExplainsWhyUndoIsDisabledAndPreservesSnapshot() {
        val spent = requireNotNull(BudgetRules.spend(budget(), 0, "2.50", 1234))
        val deleted = requireNotNull(BudgetRules.delete(spent, 0))
        showHistory(deleted, true)
        compose.onNodeWithText("Undo last transaction").performClick()
        compose.onNodeWithText("Cannot safely undo", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Reverse and delete", substring = false).assertIsNotEnabled()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(deleted, saved()) }
    }

    @Test fun emptyHistoryDisablesUndoAndHasNoDeleteActions() {
        showHistory(budget(), false)
        compose.onNodeWithText("Undo last transaction").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Delete transaction", substring = true).assertDoesNotExist()
    }

    @Test fun redXDeletesMiddleRecordAndRefreshesTotalsWhileKeepingLaterRecords() {
        val first = requireNotNull(BudgetRules.income(budget(), "10", 1234))
        val middle = requireNotNull(BudgetRules.spend(first, 0, "2.50", 1235))
        val latest = requireNotNull(BudgetRules.income(middle, "3", 1236))
        showHistory(latest, false)
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(2)
        compose.onNodeWithContentDescription("Delete transaction 2:", substring = true).performClick()
        compose.onNodeWithText("Reverse and delete", substring = false).performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
        val formatter = AppCurrency.USD.formatter()
        compose.onNodeWithText("Total spending: ${formatter.format(java.math.BigDecimal("0.00"))}").assertIsDisplayed()
        compose.onNodeWithText("Total income: ${formatter.format(java.math.BigDecimal("13.00"))}").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(listOf("20.00"), saved().bagAmounts)
            assertEquals("18.00", saved().unallocatedAmount)
            assertEquals(2, org.json.JSONArray(saved().transactionHistoryJson).length())
        }
    }

    @Test fun incomeWithInsufficientUnallocatedCannotBeDeleted() {
        val added = requireNotNull(BudgetRules.income(budget(), "10", 1234))
        val allocated = requireNotNull(BudgetRules.allocate(added, 0, "Food", "30"))
        showHistory(allocated, true)
        compose.onNodeWithContentDescription("Delete transaction 1:", substring = true).performClick()
        compose.onNodeWithText("Reverse and delete", substring = false).assertIsNotEnabled()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(allocated, saved()) }
    }

    @Test fun changedSavedBudgetRejectsPendingDeletionAndRefreshesHistory() {
        val first = requireNotNull(BudgetRules.income(budget(), "10", 1234))
        val changed = requireNotNull(BudgetRules.income(first, "3", 1235))
        showHistory(first, false)
        compose.onNodeWithContentDescription("Delete transaction 1:", substring = true).performClick()
        compose.runOnIdle { BudgetStorage.save(testContext, changed) }
        compose.onNodeWithText("Reverse and delete", substring = false).performClick()
        compose.onNodeWithText("The transaction could not be reversed", substring = true).assertIsDisplayed()
        compose.runOnIdle { assertEquals(changed, saved()) }
    }
}
