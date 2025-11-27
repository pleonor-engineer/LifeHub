package com.example.lifehub

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lifehub.ui.theme.LifeHubTheme

// ---------- SIMPLE STORAGE KEYS ----------
private const val PREFS_NAME = "budget_prefs"
private const val KEY_BUDGET = "key_budget"
private const val KEY_EXPENSES = "key_expenses"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LifeHubTheme {
                BudgetWheelApp()
            }
        }
    }
}

// ---------- DATA MODEL ----------
data class Expense(
    val id: Long,
    val label: String,
    val amount: Double
)

// ---------- ROOT UI ----------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetWheelApp() {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Simple Budget Wheel") }
            )
        }
    ) { padding ->
        BudgetScreen(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        )
    }
}

// ---------- MAIN SCREEN ----------
@Composable
fun BudgetScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current

    var totalBudgetInput by remember { mutableStateOf("1000") }
    val expenses = remember { mutableStateListOf<Expense>() }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }

    // Load saved data once when the screen starts
    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        totalBudgetInput = prefs.getString(KEY_BUDGET, "1000") ?: "1000"
        val savedExpenses = prefs.getString(KEY_EXPENSES, "") ?: ""
        expenses.clear()
        expenses.addAll(parseExpenses(savedExpenses))
    }

    val totalBudget = totalBudgetInput.toDoubleOrNull() ?: 0.0
    val totalSpent = expenses.sumOf { it.amount }
    val remaining = (totalBudget - totalSpent).coerceAtLeast(0.0)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        // ---- Budget input ----
        OutlinedTextField(
            value = totalBudgetInput,
            onValueChange = {
                totalBudgetInput = it
                saveData(context, totalBudgetInput, expenses)
            },
            label = { Text("Total budget") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // ---- Wheel + Summary ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BudgetWheel(
                totalBudget = totalBudget,
                totalSpent = totalSpent,
                modifier = Modifier
                    .size(180.dp)
                    .weight(1f)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Budget summary",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text("Budget: $%.2f".format(totalBudget))
                Text("Spent:  $%.2f".format(totalSpent))
                Text("Left:   $%.2f".format(remaining))
            }
        }

        Divider()

        // ---- Add expense form ----
        Text(
            text = "Add expense",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        var expenseLabelInput by remember { mutableStateOf("") }
        var expenseAmountInput by remember { mutableStateOf("") }

        OutlinedTextField(
            value = expenseLabelInput,
            onValueChange = { expenseLabelInput = it },
            label = { Text("Description") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = expenseAmountInput,
            onValueChange = { expenseAmountInput = it },
            label = { Text("Amount") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                val amount = expenseAmountInput.toDoubleOrNull()
                if (!expenseLabelInput.isBlank() && amount != null && amount > 0) {
                    expenses.add(
                        Expense(
                            id = System.currentTimeMillis(),
                            label = expenseLabelInput.trim(),
                            amount = amount
                        )
                    )
                    expenseLabelInput = ""
                    expenseAmountInput = ""
                    saveData(context, totalBudgetInput, expenses)
                }
            },
            modifier = Modifier.align(Alignment.End)
        ) {
            Text("Add")
        }

        Divider()

        // ---- Expense list ----
        Text(
            text = "Expenses",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        if (expenses.isEmpty()) {
            Text(
                text = "No expenses yet. Add one above.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f, fill = true)
            ) {
                items(expenses) { expense ->
                    ExpenseRow(
                        expense = expense,
                        onClick = { editingExpense = expense }
                    )
                }
            }
        }

        // ---- Edit dialog ----
        if (editingExpense != null) {
            EditExpenseDialog(
                expense = editingExpense!!,
                onDismiss = { editingExpense = null },
                onSave = { newLabel, newAmount ->
                    val index = expenses.indexOfFirst { it.id == editingExpense!!.id }
                    if (index != -1) {
                        expenses[index] = editingExpense!!.copy(
                            label = newLabel,
                            amount = newAmount
                        )
                        saveData(context, totalBudgetInput, expenses)
                    }
                    editingExpense = null
                },
                onDelete = {
                    expenses.removeAll { it.id == editingExpense!!.id }
                    saveData(context, totalBudgetInput, expenses)
                    editingExpense = null
                }
            )
        }
    }
}

// ---------- BUDGET WHEEL ----------
@Composable
fun BudgetWheel(
    totalBudget: Double,
    totalSpent: Double,
    modifier: Modifier = Modifier
) {
    // Avoid division by zero
    val safeBudget = if (totalBudget <= 0.0) 1.0 else totalBudget
    val fractionSpent = (totalSpent / safeBudget).coerceIn(0.0, 1.0)

    val remainingColor = MaterialTheme.colorScheme.surfaceVariant
    val spentColor = MaterialTheme.colorScheme.primary

    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = size.minDimension * 0.17f
            val radius = size.minDimension / 2f

            val topLeft = Offset(
                x = (size.width - 2 * radius) / 2f,
                y = (size.height - 2 * radius) / 2f
            )
            val arcSize = Size(2 * radius, 2 * radius)

            // Base circle = remaining
            drawArc(
                color = remainingColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Spent arc on top
            drawArc(
                color = spentColor,
                startAngle = -90f,
                sweepAngle = (360f * fractionSpent).toFloat(),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Spent",
                fontSize = 14.sp
            )
            Text(
                text = "$%.0f".format(totalSpent),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "of $%.0f".format(totalBudget),
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ---------- EXPENSE ROW ----------
@Composable
fun ExpenseRow(
    expense: Expense,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = expense.label,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            text = "$%.2f".format(expense.amount),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

// ---------- EDIT DIALOG ----------
@Composable
fun EditExpenseDialog(
    expense: Expense,
    onDismiss: () -> Unit,
    onSave: (String, Double) -> Unit,
    onDelete: () -> Unit
) {
    var label by remember { mutableStateOf(expense.label) }
    var amountText by remember { mutableStateOf(expense.amount.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit expense") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (!label.isBlank() && amount != null && amount > 0) {
                        onSave(label.trim(), amount)
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) {
                    Text("Delete")
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}

// ---------- STORAGE HELPERS ----------
private fun saveData(context: Context, budget: String, expenses: List<Expense>) {
    val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    prefs.edit()
        .putString(KEY_BUDGET, budget)
        .putString(KEY_EXPENSES, serializeExpenses(expenses))
        .apply()
}

// Simple (not bulletproof) serialization: id,label,amount|id,label,amount|...
// Avoid commas/pipes in labels for now.
private fun serializeExpenses(expenses: List<Expense>): String =
    expenses.joinToString(separator = "|") { "${it.id},${it.label},${it.amount}" }

private fun parseExpenses(data: String): List<Expense> {
    if (data.isBlank()) return emptyList()
    return data.split("|").mapNotNull { part ->
        val pieces = part.split(",")
        if (pieces.size != 3) return@mapNotNull null
        val id = pieces[0].toLongOrNull() ?: return@mapNotNull null
        val amount = pieces[2].toDoubleOrNull() ?: return@mapNotNull null
        Expense(id = id, label = pieces[1], amount = amount)
    }
}

// ---------- PREVIEW ----------
@Preview(showBackground = true)
@Composable
fun BudgetWheelPreview() {
    LifeHubTheme {
        BudgetWheelApp()
    }
}
