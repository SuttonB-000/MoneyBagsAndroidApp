package com.example.moneybags

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.moneybags.ui.theme.DeepBlue
import com.example.moneybags.ui.theme.MoneyBagsTheme
import com.example.moneybags.ui.theme.SoftNeutral
import org.json.JSONArray
import java.math.BigDecimal
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

class TransactionHistoryActivity : ComponentActivity() {

    private var darkModeEnabled by mutableStateOf(false)
    private var textScale by mutableStateOf(AppPreferences.DEFAULT_TEXT_SCALE)
    private var selectedCurrency by mutableStateOf(AppCurrency.USD)
    private var loadResult by mutableStateOf<BudgetLoadResult>(BudgetLoadResult.Missing)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Load before restoring the lazy list so an empty first frame cannot reset its scroll position.
        loadResult = BudgetStorage.load(this)

        updatePreferences()
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            MoneyBagsTheme(darkTheme = darkModeEnabled, textScale = textScale) {
                TransactionHistoryScreen(
                    snapshot = (loadResult as? BudgetLoadResult.Success)?.snapshot,
                    loadFailed = loadResult is BudgetLoadResult.Failure,
                    currency = selectedCurrency,
                    onBack = { finish() },
                    onUndo = { expected, index ->
                        val updated = BudgetStorage.undoTransaction(this, expected, expected.transactionHistoryJson, index)
                        loadResult = if (updated != null) BudgetLoadResult.Success(updated) else BudgetStorage.load(this)
                        updated != null
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadResult = BudgetStorage.load(this)
        updatePreferences()
    }

    private fun updatePreferences() {
        darkModeEnabled = AppPreferences.isDarkModeEnabled(this)
        textScale = AppPreferences.getTextScale(this)
        selectedCurrency = AppPreferences.getCurrency(this)
    }
}

private data class TransactionRecord(
    val index: Int,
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
            index = index,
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
internal fun TransactionHistoryScreen(
    snapshot: BudgetSnapshot?,
    loadFailed: Boolean,
    currency: AppCurrency,
    onBack: () -> Unit,
    onUndo: (BudgetSnapshot, Int) -> Boolean
) {
    val historyJson = snapshot?.transactionHistoryJson ?: "[]"
    val records = remember(historyJson) { readTransactions(historyJson) }
    // A changed snapshot invalidates the selection rather than reusing a shifted row index.
    // Pending confirmations are deliberately dismissed on activity recreation.
    var selectedIndex by remember(snapshot) { mutableStateOf<Int?>(null) }
    val selected = records.find { it.index == selectedIndex }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val successMessage = stringResource(R.string.transaction_undone)
    val failureMessage = stringResource(R.string.undo_failed)
    val formatter = currency.formatter()
    val totalIncome = records
        .filter { it.type == "income" }
        .fold(BigDecimal.ZERO) { total, record -> total + record.amount }
    val totalSpending = records
        .filter { it.type == "spending" }
        .fold(BigDecimal.ZERO) { total, record -> total + record.amount }

    if (selected != null && snapshot != null && !loadFailed) {
        val canUndo = BudgetRules.undoTransaction(snapshot, historyJson, selected.index) != null
        AlertDialog(
            onDismissRequest = { selectedIndex = null },
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(stringResource(R.string.delete_transaction_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(if (selected.type == "income") {
                        stringResource(R.string.undo_income_description, formatter.format(selected.amount))
                    } else {
                        stringResource(R.string.undo_spending_description, formatter.format(selected.amount), selected.bagName)
                    })
                    Text(DateFormat.getDateTimeInstance().format(Date(selected.timestamp)))
                    Text(stringResource(if (canUndo) R.string.undo_removes_record else R.string.undo_unavailable))
                }
            },
            confirmButton = {
                TextButton(
                    enabled = canUndo,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    ),
                    onClick = {
                        selectedIndex = null
                        val saved = onUndo(snapshot, selected.index)
                        scope.launch { snackbarHostState.showSnackbar(if (saved) successMessage else failureMessage) }
                    }
                ) { Text(stringResource(R.string.reverse_and_delete)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { selectedIndex = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
                ) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                        TextButton(
                            enabled = records.isNotEmpty(),
                            onClick = { selectedIndex = records.lastOrNull()?.index }
                        ) { Text(stringResource(R.string.undo_last_transaction)) }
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
                    val description = if (record.type == "spending") {
                        stringResource(R.string.spending_entry, record.bagName)
                    } else {
                        stringResource(R.string.income_entry)
                    }
                    val dateLabel = DateFormat.getDateTimeInstance().format(Date(record.timestamp))
                    val deleteLabel = stringResource(R.string.delete_transaction_action,
                        record.index + 1, description, formatter.format(record.amount), dateLabel)
                    val deleteColor = MaterialTheme.colorScheme.error
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(description, style = MaterialTheme.typography.bodyLarge)
                                Text(formatter.format(record.amount))
                                Text(
                                    dateLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                            }
                            IconButton(
                                onClick = { selectedIndex = record.index },
                                modifier = Modifier.size(48.dp).semantics { contentDescription = deleteLabel }
                            ) {
                                Canvas(Modifier.size(18.dp)) {
                                    drawLine(deleteColor, Offset.Zero, Offset(size.width, size.height),
                                        strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                                    drawLine(deleteColor, Offset(size.width, 0f), Offset(0f, size.height),
                                        strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
