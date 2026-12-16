package com.feelgoodinc.paymentapp.ui.groups

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.feelgoodinc.paymentapp.data.AppViewModel
import com.feelgoodinc.paymentapp.data.balanceText
import com.feelgoodinc.paymentapp.data.money
import com.feelgoodinc.paymentapp.data.perPersonText
import com.feelgoodinc.paymentapp.ui.components.AppScreen
import com.feelgoodinc.paymentapp.ui.components.ClickableRow
import com.feelgoodinc.paymentapp.ui.components.MissingScreen
import com.feelgoodinc.paymentapp.ui.components.Placeholder
import com.feelgoodinc.paymentapp.ui.components.PrimaryButton
import com.feelgoodinc.paymentapp.ui.components.SecondaryButton
import com.feelgoodinc.paymentapp.ui.components.SectionTitle
import com.feelgoodinc.paymentapp.ui.components.offlineState
import com.feelgoodinc.paymentapp.ui.theme.balanceColor
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage

/** 07 Individual group – the shared group destination. */
@Composable
fun GroupScreen(
    vm: AppViewModel,
    groupId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAddExpense: () -> Unit,
    onOpenExpense: (expenseId: String) -> Unit,
    onOpenBalances: () -> Unit,
) {
    val group = vm.group(groupId)
    if (group == null) {
        MissingScreen(onBack)
        return
    }
    val debts = vm.debts(groupId)

    AppScreen(
        title = group.name,
        onBack = onBack,
        actionText = "Edit",
        onAction = onEdit,
        offline = vm.offlineState(message = "Showing previously synced group data."),
        bottomContent = { PrimaryButton("+ Add expense", onClick = onAddExpense) },
    ) {
        val cover = group.imageUri
        if (cover != null) {
            AsyncImage(
                model = cover,
                contentDescription = "Group cover",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
                    .clip(RoundedCornerShape(12.dp)),
            )
        } else {
            Placeholder("Group cover", 100.dp)
        }
        Text("${group.memberIds.size} members · ${group.memberIds.joinToString { vm.firstName(it) }}")
        if (group.description.isNotBlank()) Text(group.description, style = MaterialTheme.typography.bodySmall)

        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val myNet = vm.myNet(groupId)
                Text(balanceText(myNet), style = MaterialTheme.typography.titleMedium, color = balanceColor(myNet))
                debts.filter { it.fromId == vm.myId }.forEach {
                    Text("You owe ${money(it.amount)} to ${vm.user(it.toId).name}", color = balanceColor(-it.amount))
                }
                debts.filter { it.toId == vm.myId }.forEach {
                    Text("${vm.user(it.fromId).name} owes you ${money(it.amount)}", color = balanceColor(it.amount))
                }
                SecondaryButton("View balances / settle up", onClick = onOpenBalances)
            }
        }

        SectionTitle("Activity")
        val expenses = vm.expensesIn(groupId)
        if (expenses.isEmpty()) Text("No expenses yet.")
        expenses.forEach { e ->
            ClickableRow(
                title = e.description,
                subtitle = "${vm.firstName(e.paidById)} paid ${money(e.amount)} · ${e.date}",
                trailing = perPersonText(e.amount, e.splitBetween.size),
            ) { onOpenExpense(e.id) }
        }
        vm.paymentsIn(groupId).forEach { p ->
            ClickableRow(
                title = "Payment",
                subtitle = "${vm.firstName(p.fromId)} paid ${vm.firstName(p.toId)} · ${p.date}",
                trailing = money(p.amount),
            )
        }
    }
}

@SuppressLint("ViewModelConstructorInComposable")
@Preview
@Composable
fun GroupScreenPreview() {
    GroupScreen(
        vm = AppViewModel.preview(),
        groupId = "g1",
        onBack = {},
        onEdit = {},
        onAddExpense = {},
        onOpenExpense = {},
        onOpenBalances = {},
    )
}