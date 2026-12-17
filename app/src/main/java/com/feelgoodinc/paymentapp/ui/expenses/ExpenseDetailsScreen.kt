package com.feelgoodinc.paymentapp.ui.expenses

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.feelgoodinc.paymentapp.data.AppViewModel
import com.feelgoodinc.paymentapp.data.DebtCalculation
import com.feelgoodinc.paymentapp.data.money
import com.feelgoodinc.paymentapp.ui.components.AppScreen
import com.feelgoodinc.paymentapp.ui.components.ClickableRow
import com.feelgoodinc.paymentapp.ui.components.LabelValue
import com.feelgoodinc.paymentapp.ui.components.MissingScreen
import com.feelgoodinc.paymentapp.ui.components.Placeholder
import com.feelgoodinc.paymentapp.ui.components.PrimaryButton
import com.feelgoodinc.paymentapp.ui.components.SecondaryButton
import com.feelgoodinc.paymentapp.ui.components.SectionTitle
import com.feelgoodinc.paymentapp.ui.components.offlineState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage

/** 18 Expense details – view, Edit → 19, Back → wherever it was opened from (07 or 04). */
@Composable
fun ExpenseDetailsScreen(
    vm: AppViewModel,
    expenseId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
) {
    val expense = vm.expense(expenseId)
    if (expense == null) {
        MissingScreen(onBack)
        return
    }
    var showReceipt by remember { mutableStateOf(false) }
    val shares = DebtCalculation.split(expense.amount, expense.splitBetween)

    AppScreen(
        title = expense.description,
        onBack = onBack,
        actionText = "Edit",
        onAction = onEdit,
        offline = vm.offlineState(message = "Showing previously synced expense details."),
    ) {
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(money(expense.amount), style = MaterialTheme.typography.titleLarge)
                Text("${vm.group(expense.groupId)?.name.orEmpty()} · ${expense.date}")
                Text("Paid by ${vm.fullName(expense.paidById)}")
            }
        }

        SectionTitle("Split equally")
        expense.splitBetween.forEach {
            ClickableRow(vm.fullName(it), trailing = money(shares[it] ?: 0L))
            HorizontalDivider()
        }

        // 18 · View receipt – an action on the row, not a separate screen. Unavailable offline.
        when {
            !expense.hasReceipt -> ClickableRow("Receipt", "No receipt attached")
            !vm.isOnline -> ClickableRow("Receipt", "Photo attached · Unavailable offline", trailing = "Offline")
            else -> ClickableRow("Receipt", "Photo attached", trailing = "View ›") { showReceipt = true }
        }
        HorizontalDivider()
        if (expense.hasReceipt && !vm.isOnline) {
            Text("Connect to the internet to view this receipt.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (expense.note.isNotBlank()) {
            Text(expense.note, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SecondaryButton("Edit expense", onClick = onEdit)
    }

    if (showReceipt) {
        AlertDialog(
            onDismissRequest = { showReceipt = false },
            title = { Text("Receipt") },
            text = {
                AsyncImage(
                    model = expense.receiptUri,
                    contentDescription = "Receipt for ${expense.description}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
            },
            confirmButton = { TextButton(onClick = { showReceipt = false }) { Text("Close") } },
        )
    }
}

@SuppressLint("ViewModelConstructorInComposable")
@Preview
@Composable
fun ExpenseDetailsScreenPreview() {
    ExpenseDetailsScreen(
        vm = AppViewModel.preview(),
        expenseId = "e1",
        onBack = {},
        onEdit = {},
    )
}
