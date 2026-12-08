package com.example.moneybags

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import com.example.moneybags.ui.theme.MoneyBagsTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AddBagTileTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val stores = mutableSetOf<String>()
    private val testContext by lazy {
        object : ContextWrapper(compose.activity) {
            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                val isolatedName = "add_bag_tile_test_$name"
                stores.add(isolatedName)
                return super.getSharedPreferences(isolatedName, mode)
            }
        }
    }

    @After
    fun clearTestData() {
        stores.forEach { name ->
            compose.activity.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    private fun showHome(
        names: List<String> = listOf("Groceries", "Savings"),
        darkTheme: Boolean = false,
        textScale: Float = 1f
    ) {
        BudgetStorage.save(
            testContext,
            BudgetSnapshot(ArrayList(names), ArrayList(names.map { "0.00" }), "25.00", "[]")
        )
        compose.setContent {
            CompositionLocalProvider(LocalContext provides testContext) {
                MoneyBagsTheme(darkTheme = darkTheme, textScale = textScale) { HomeScreen() }
            }
        }
    }

    @Test
    fun semanticActionsSelectSpendingAndEditWithoutTouchGestures() {
        showHome()
        compose.onNodeWithText("Track Spending").performClick()
        compose.onNodeWithText("Groceries").performClick()
        compose.onNodeWithText("Subtract from Groceries").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Groceries").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnLongClick)
        compose.onNodeWithText("Edit Money Bag").assertIsDisplayed()
    }

    @Test
    fun corruptSnapshotRequiresConfirmedResetAndKeepsRecoveryCopy() {
        val preferences = testContext.getSharedPreferences("money_bags_budget", Context.MODE_PRIVATE)
        val corrupt = "{unreadable budget"
        preferences.edit().putString("budget_snapshot", corrupt).commit()
        compose.setContent {
            CompositionLocalProvider(LocalContext provides testContext) {
                MoneyBagsTheme { HomeScreen() }
            }
        }
        compose.onNodeWithText("Unable to load saved budget").assertIsDisplayed()
        compose.onNodeWithText("Add Income").assertDoesNotExist()
        compose.onNodeWithText("Retry").performClick()
        compose.runOnIdle { assertEquals(corrupt, preferences.getString("budget_snapshot", null)) }
        compose.onNodeWithText("Reset budget").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.runOnIdle { assertEquals(corrupt, preferences.getString("budget_snapshot", null)) }
        compose.onNodeWithText("Reset budget").performClick()
        compose.onNodeWithText("Reset and start again").performClick()
        compose.onNodeWithText("Add Income").assertIsDisplayed()
        compose.runOnIdle {
            assertEquals(corrupt, preferences.getString("budget_snapshot_before_reset", null))
            assertEquals("0.00", (BudgetStorage.load(testContext) as BudgetLoadResult.Success).snapshot.unallocatedAmount)
        }
    }

    @Test
    fun tappingAddBagTileCreatesZeroBalanceBag() {
        showHome()
        compose.onNodeWithText("Add Bag").performScrollTo().performClick()
        compose.onNodeWithText("Add a New Money Bag").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("Travel")
        compose.onNode(hasText("Add Bag") and hasAnyAncestor(isDialog())).performClick()
        compose.onNodeWithText("Travel").assertIsDisplayed()
        compose.onNodeWithText("Add Bag").performScrollTo().assertIsDisplayed()
        compose.runOnIdle {
            val saved = (BudgetStorage.load(testContext) as BudgetLoadResult.Success).snapshot
            assertEquals(listOf("Groceries", "Savings", "Travel"), saved.bagNames)
            assertEquals(listOf("0.00", "0.00", "0.00"), saved.bagAmounts)
            assertEquals("25.00", saved.unallocatedAmount)
        }
    }

    @Test
    fun emptyBudgetStillOffersAddBagAndCancelPreservesBudget() {
        showHome(emptyList(), darkTheme = true, textScale = 1.5f)
        compose.onNodeWithText("Add Bag").assertIsDisplayed().performClick()
        compose.onNode(hasSetTextAction()).performTextInput("Cancelled bag")
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Add a New Money Bag").assertDoesNotExist()
        compose.onNodeWithText("Add Bag").assertIsDisplayed()
        compose.runOnIdle {
            val saved = (BudgetStorage.load(testContext) as BudgetLoadResult.Success).snapshot
            assertEquals(emptyList<String>(), saved.bagNames)
            assertEquals("25.00", saved.unallocatedAmount)
        }
    }

    @Test
    fun addBagExitsSpendingSelectionWithoutChangingMoney() {
        showHome()
        compose.onNodeWithText("Track Spending").performClick()
        compose.onNodeWithText("Tap a money bag to choose where to subtract money.").assertIsDisplayed()
        compose.onNodeWithText("Add Bag").performScrollTo().performClick()
        compose.onNodeWithText("Add a New Money Bag").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Tap a money bag to choose where to subtract money.").assertDoesNotExist()
        compose.runOnIdle {
            val saved = (BudgetStorage.load(testContext) as BudgetLoadResult.Success).snapshot
            assertEquals(listOf("Groceries", "Savings"), saved.bagNames)
            assertEquals("25.00", saved.unallocatedAmount)
            assertEquals("[]", saved.transactionHistoryJson)
        }
    }

    @Test
    fun addBagRemainsReachableAtEndOfLongGrid() {
        showHome((1..12).map { "Bag $it" })
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(12)
        compose.onNodeWithText("Add Bag").assertIsDisplayed().performClick()
        compose.onNodeWithText("Add a New Money Bag").assertIsDisplayed()
    }

    @Test
    fun longPressEditStillWorksAndAddTileStartsFreshDialog() {
        showHome(listOf("Groceries", "Savings", "Travel"))
        compose.onNodeWithText("Groceries").performTouchInput { longClick() }
        compose.onNodeWithText("Edit Money Bag").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Add Bag").performScrollTo().performClick()
        compose.onNodeWithText("Add a New Money Bag").assertIsDisplayed()
        compose.onNodeWithText("Save Changes").assertDoesNotExist()
    }
}
