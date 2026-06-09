package com.studentbudgettracker.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = TransactionStore(this)

        setContent {
            StudentBudgetTheme {
                BudgetApp(store)
            }
        }
    }
}

enum class TransactionType { Income, Expense }

data class BudgetTransaction(
    val id: String,
    val type: TransactionType,
    val title: String,
    val category: String,
    val amount: Double,
    val date: LocalDate
)

class TransactionStore(context: Context) {
    private val prefs = context.getSharedPreferences("student-budget", Context.MODE_PRIVATE)
    private val formatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun load(): List<BudgetTransaction> {
        val raw = prefs.getString("transactions", "[]") ?: "[]"
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id", "").trim()
                    val type = item.optString("type", "").trim()
                    val title = item.optString("title", "").trim()
                    val category = item.optString("category", "").trim()
                    val amount = item.optDouble("amount", Double.NaN)
                    val dateString = item.optString("date", "").trim()

                    if (id.isBlank() || type.isBlank() || title.isBlank() || category.isBlank()) continue
                    if (amount.isNaN() || amount <= 0.0) continue

                    val parsedType = runCatching { TransactionType.valueOf(type) }.getOrNull() ?: continue
                    val parsedDate = runCatching { LocalDate.parse(dateString, formatter) }.getOrNull() ?: continue

                    add(
                        BudgetTransaction(
                            id = id,
                            type = parsedType,
                            title = title,
                            category = category,
                            amount = amount,
                            date = parsedDate
                        )
                    )
                }
            }.sortedByDescending { it.date }
        }.getOrElse { emptyList() }
    }

    fun save(transactions: List<BudgetTransaction>) {
        val array = JSONArray()
        transactions.forEach { transaction ->
            array.put(
                JSONObject()
                    .put("id", transaction.id)
                    .put("type", transaction.type.name)
                    .put("title", transaction.title)
                    .put("category", transaction.category)
                    .put("amount", transaction.amount)
                    .put("date", transaction.date.format(formatter))
            )
        }
        prefs.edit().putString("transactions", array.toString()).apply()
    }
}

private val currency = NumberFormat.getCurrencyInstance(Locale.US)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetApp(store: TransactionStore) {
    val transactions = remember { mutableStateListOf<BudgetTransaction>() }
    var selectedTab by rememberSaveable { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        transactions.clear()
        transactions.addAll(store.load())
    }

    fun persist() {
        transactions.sortByDescending { it.date }
        store.save(transactions)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Student Budget", fontWeight = FontWeight.Bold)
                        Text("Track money for campus life", style = MaterialTheme.typography.bodySmall)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF7F7F2))
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Savings, contentDescription = null) },
                    text = { Text("Budget") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                    text = { Text("Reports") }
                )
            }

            if (selectedTab == 0) {
                BudgetScreen(
                    transactions = transactions,
                    onAdd = {
                        transactions.add(0, it)
                        persist()
                    },
                    onDelete = {
                        transactions.remove(it)
                        persist()
                    }
                )
            } else {
                ReportsScreen(transactions)
            }
        }
    }
}

@Composable
fun BudgetScreen(
    transactions: List<BudgetTransaction>,
    onAdd: (BudgetTransaction) -> Unit,
    onDelete: (BudgetTransaction) -> Unit
) {
    val income = transactions.filter { it.type == TransactionType.Income }.sumOf { it.amount }
    val expenses = transactions.filter { it.type == TransactionType.Expense }.sumOf { it.amount }
    val balance = income - expenses

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            BalanceCard(balance, income, expenses)
        }
        item {
            AddTransactionCard(onAdd)
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.History, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Recent transactions", style = MaterialTheme.typography.titleMedium)
            }
        }
        if (transactions.isEmpty()) {
            item {
                EmptyState("No transactions yet. Add income or expenses to start tracking.")
            }
        } else {
            items(transactions, key = { it.id }) { transaction ->
                TransactionRow(transaction, onDelete)
            }
        }
    }
}

@Composable
fun BalanceCard(balance: Double, income: Double, expenses: Double) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1F6F5B)),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("Current balance", color = Color(0xFFEAF5EF))
            Text(
                currency.format(balance),
                style = MaterialTheme.typography.headlineLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MoneyPill("Income", income, Color(0xFFB8F2CF), Modifier.weight(1f))
                MoneyPill("Expenses", expenses, Color(0xFFFFD6A5), Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun MoneyPill(label: String, value: Double, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(color.copy(alpha = 0.18f), RoundedCornerShape(8.dp))
            .padding(12.dp)
    ) {
        Text(label, color = Color.White, style = MaterialTheme.typography.labelMedium)
        Text(currency.format(value), color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun AddTransactionCard(onAdd: (BudgetTransaction) -> Unit) {
    var type by rememberSaveable { mutableStateOf(TransactionType.Expense) }
    var title by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    fun sanitizeAmountInput(input: String): String {
        val filtered = buildString {
            var seenDot = false
            for (char in input) {
                when {
                    char.isDigit() -> append(char)
                    char == '.' && !seenDot -> {
                        append(char)
                        seenDot = true
                    }
                }
            }
        }
        return filtered
    }

    Card(shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Add transaction", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = { type = TransactionType.Income },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Income")
                }
                TextButton(
                    onClick = { type = TransactionType.Expense },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Expense")
                }
            }

            Text(
                "Selected: ${type.name}",
                color = if (type == TransactionType.Income) Color(0xFF1F6F5B) else Color(0xFFB45309),
                fontWeight = FontWeight.SemiBold
            )

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    errorMessage = null
                },
                label = { Text("Title") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = amount,
                onValueChange = {
                    amount = sanitizeAmountInput(it)
                    errorMessage = null
                },
                label = { Text("Amount") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = category,
                onValueChange = {
                    category = it
                    errorMessage = null
                },
                label = { Text("Category, e.g. Books, Food, Tuition") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Button(
                onClick = {
                    val parsedAmount = amount.toDoubleOrNull()
                    if (title.isNotBlank() && category.isNotBlank() && parsedAmount != null && parsedAmount > 0) {
                        onAdd(
                            BudgetTransaction(
                                id = UUID.randomUUID().toString(),
                                type = type,
                                title = title.trim(),
                                category = category.trim(),
                                amount = parsedAmount,
                                date = LocalDate.now()
                            )
                        )
                        title = ""
                        amount = ""
                        category = ""
                        errorMessage = null
                    } else {
                        errorMessage = "Enter a title, category, and amount greater than zero."
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Save transaction")
            }

            errorMessage?.let {
                Text(it, color = Color(0xFFB45309), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun TransactionRow(transaction: BudgetTransaction, onDelete: (BudgetTransaction) -> Unit) {
    val isIncome = transaction.type == TransactionType.Income
    Card(shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                if (isIncome) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                contentDescription = null,
                tint = if (isIncome) Color(0xFF1F6F5B) else Color(0xFFB45309)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(transaction.title, fontWeight = FontWeight.SemiBold)
                Text(
                    "${transaction.category} - ${transaction.date.format(DateTimeFormatter.ofPattern("MMM d"))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF5F6B63)
                )
            }
            Text(
                (if (isIncome) "+" else "-") + currency.format(transaction.amount),
                fontWeight = FontWeight.Bold,
                color = if (isIncome) Color(0xFF1F6F5B) else Color(0xFFB45309)
            )
            IconButton(onClick = { onDelete(transaction) }) {
                Icon(Icons.Default.Delete, contentDescription = "Delete transaction")
            }
        }
    }
}

@Composable
fun ReportsScreen(transactions: List<BudgetTransaction>) {
    val currentMonth = LocalDate.now().month
    val monthly = transactions.filter { it.date.month == currentMonth && it.date.year == LocalDate.now().year }
    val income = monthly.filter { it.type == TransactionType.Income }.sumOf { it.amount }
    val expenses = monthly.filter { it.type == TransactionType.Expense }.sumOf { it.amount }
    val categoryTotals = monthly
        .filter { it.type == TransactionType.Expense }
        .groupBy { it.category }
        .mapValues { entry -> entry.value.sumOf { it.amount } }
        .toList()
        .sortedByDescending { it.second }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("${currentMonth.displayName()} report", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    ReportLine("Income", income, Color(0xFF1F6F5B))
                    ReportLine("Expenses", expenses, Color(0xFFB45309))
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    ReportLine("Net", income - expenses, Color(0xFF23312B))
                }
            }
        }

        item {
            Text("Expense breakdown", style = MaterialTheme.typography.titleMedium)
        }

        if (categoryTotals.isEmpty()) {
            item {
                EmptyState("No expenses recorded for this month.")
            }
        } else {
            items(categoryTotals) { (category, total) ->
                Card(shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(category, fontWeight = FontWeight.SemiBold)
                        Text(currency.format(total), color = Color(0xFFB45309), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ReportLine(label: String, value: Double, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label)
        Text(currency.format(value), color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun EmptyState(message: String) {
    Surface(
        color = Color(0xFFE8EEE9),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(message, modifier = Modifier.padding(16.dp), color = Color(0xFF4C5D53))
    }
}

@Composable
fun StudentBudgetTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF1F6F5B),
            secondary = Color(0xFF4472CA),
            tertiary = Color(0xFFE0A458),
            background = Color(0xFFF7F7F2),
            surface = Color.White,
            onPrimary = Color.White,
            onSecondary = Color.White,
            onTertiary = Color(0xFF23312B)
        ),
        content = content
    )
}

private fun Month.displayName(): String {
    return name.lowercase()
        .replaceFirstChar { it.titlecase(Locale.getDefault()) }
}
