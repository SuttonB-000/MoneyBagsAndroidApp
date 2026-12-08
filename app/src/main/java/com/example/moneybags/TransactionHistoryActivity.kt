package com.example.moneybags

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.moneybags.ui.theme.DeepBlue
import com.example.moneybags.ui.theme.MoneyBagsTheme
import com.example.moneybags.ui.theme.SoftNeutral
import org.json.JSONArray
import java.math.BigDecimal
import java.text.DateFormat
import java.util.Date

class TransactionHistoryActivity : ComponentActivity() {
    companion object {
        const val EXTRA_HISTORY_JSON = "com.example.moneybags.extra.HISTORY_JSON"
    }

    private var darkModeEnabled by mutableStateOf(false)
    private var textScale by mutableStateOf(AppPreferences.DEFAULT_TEXT_SCALE)
    private var selectedCurrency by mutableStateOf(AppCurrency.USD)
    private var loadResult by mutableStateOf<BudgetLoadResult>(BudgetLoadResult.Missing)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Load before restoring the lazy list so an empty first frame cannot reset its scroll position.
        loadResult = BudgetStorage.load(this)
        val passedHistory = intent.getStringExtra(EXTRA_HISTORY_JSON)
        updatePreferences()
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            MoneyBagsTheme(darkTheme = darkModeEnabled, textScale = textScale) {
                TransactionHistoryScreen(
                    historyJson = passedHistory
                        ?: (loadResult as? BudgetLoadResult.Success)?.snapshot?.transactionHistoryJson
                        ?: "[]",
                    loadFailed = passedHistory == null && loadResult is BudgetLoadResult.Failure,
                    currency = selectedCurrency,
                    onBack = { finish() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updatePreferences()
    }

    private fun updatePreferences() {
        darkModeEnabled = AppPreferences.isDarkModeEnabled(this)
        textScale = AppPreferences.getTextScale(this)
        selectedCurrency = AppPreferences.getCurrency(this)
    }
}

private data class TransactionRecord(
    val type: String,
    val amount: BigDecimal,
    val bagName: String,
    val timestamp: Long
)

private fun readTransactions(historyJson: String): List<TransactionRecord> = try {
    val history = JSONArray(historyJson)
    (0 until history.length()).mapNotNull { index ->
        val item = history.optJSONObject(index) ?: return@mapNotNull null
        val amount = item.optString("amount").toBigDecimalOrNull() ?: return@mapNotNull null
        TransactionRecord(
            type = item.optString("type"),
            amount = amount,
            bagName = item.optString("bagName"),
            timestamp = item.optLong("timestamp")
        )
    }
} catch (_: Exception) {
    emptyList()
}

@Composable
private fun TransactionHistoryScreen(
    historyJson: String,
    loadFailed: Boolean,
    currency: AppCurrency,
    onBack: () -> Unit
) {
    val records = remember(historyJson) { readTransactions(historyJson) }
    val formatter = currency.formatter()
    val totalIncome = records
        .filter { it.type == "income" }
        .fold(BigDecimal.ZERO) { total, record -> total + record.amount }
    val totalSpending = records
        .filter { it.type == "spending" }
        .fold(BigDecimal.ZERO) { total, record -> total + record.amount }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Surface(color = DeepBlue, contentColor = SoftNeutral) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onBack,
                        colors = ButtonDefaults.textButtonColors(contentColor = SoftNeutral)
                    ) {
                        Text(stringResource(R.string.back))
                    }
                    Text(
                        text = stringResource(R.string.transaction_history),
                        modifier = Modifier.padding(start = 8.dp),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!loadFailed) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            stringResource(R.string.total_income, formatter.format(totalIncome)),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            stringResource(R.string.total_spending, formatter.format(totalSpending)),
                            style = MaterialTheme.typography.titleMedium
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    }
                }
            }
            if (loadFailed) {
                item {
                    Text(stringResource(R.string.budget_load_failed))
                    Text(stringResource(R.string.budget_preserved))
                }
            } else if (records.isEmpty()) {
                item { Text(stringResource(R.string.no_transactions)) }
            } else {
                items(records.asReversed()) { record ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val description = if (record.type == "spending") {
                                stringResource(R.string.spending_entry, record.bagName)
                            } else {
                                stringResource(R.string.income_entry)
                            }
                            Text(description, style = MaterialTheme.typography.bodyLarge)
                            Text(formatter.format(record.amount))
                        }
                        val dateLabel = DateFormat.getDateTimeInstance().format(Date(record.timestamp))
                        Text(
                            dateLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
