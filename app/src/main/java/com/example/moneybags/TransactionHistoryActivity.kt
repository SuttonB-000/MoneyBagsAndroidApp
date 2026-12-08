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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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
    private var darkModeEnabled by mutableStateOf(false)
    private var textScale by mutableStateOf(AppPreferences.DEFAULT_TEXT_SCALE)
    private var selectedCurrency by mutableStateOf(AppCurrency.USD)
    private var historyJson by mutableStateOf("[]")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        historyJson = intent.getStringExtra(EXTRA_HISTORY) ?: "[]"
        updatePreferences()
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            MoneyBagsTheme(darkTheme = darkModeEnabled, textScale = textScale) {
                TransactionHistoryScreen(
                    historyJson = historyJson,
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

    companion object {
        const val EXTRA_HISTORY = "transaction_history_json"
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
    currency: AppCurrency,
    onBack: () -> Unit
) {
    val records = readTransactions(historyJson)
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
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                stringResource(R.string.total_income, formatter.format(totalIncome)),
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                stringResource(R.string.total_spending, formatter.format(totalSpending)),
                style = MaterialTheme.typography.titleMedium
            )
            Divider(modifier = Modifier.padding(vertical = 4.dp))

            if (records.isEmpty()) {
                Text(stringResource(R.string.no_transactions))
            } else {
                records.asReversed().forEach { record ->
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
                        Divider()
                    }
                }
            }
        }
    }
}
