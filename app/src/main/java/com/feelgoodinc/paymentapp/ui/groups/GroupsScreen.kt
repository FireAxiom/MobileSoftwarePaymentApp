package com.feelgoodinc.paymentapp.ui.groups

import android.annotation.SuppressLint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.feelgoodinc.paymentapp.data.AppViewModel
import com.feelgoodinc.paymentapp.data.balanceText
import com.feelgoodinc.paymentapp.data.money
import com.feelgoodinc.paymentapp.ui.components.AppScreen
import com.feelgoodinc.paymentapp.ui.components.AppTextField
import com.feelgoodinc.paymentapp.ui.components.GroupCard
import com.feelgoodinc.paymentapp.ui.components.PrimaryButton
import com.feelgoodinc.paymentapp.ui.components.offlineState
import com.feelgoodinc.paymentapp.ui.theme.balanceColor

/** 05 Groups tab – search, select, create. */
@Composable
fun GroupsScreen(
    vm: AppViewModel,
    onOpenGroup: (groupId: String) -> Unit,
    onCreateGroup: () -> Unit,
    isLoadingGroups: Boolean = vm.isLoadingGroups,
    isSlowConnection: Boolean = vm.isSlowGroupsConnection,
    groupsError: String? = vm.groupsError,
    onRetryLoadGroups: () -> Unit = vm::retryLoadGroups,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = vm.groups.filter { it.name.contains(query.trim(), ignoreCase = true) }

    AppScreen(
        title = "Groups",
        offline = vm.offlineState(message = "Showing previously synced groups."),
        bottomContent = { PrimaryButton("+ Create group", onClick = onCreateGroup) },
    ) {
        if (isSlowConnection && isLoadingGroups) {
            SlowConnectionBanner()
        }

        AppTextField(query, { query = it }, "Search groups")

        when {
            groupsError != null -> {
                GroupsErrorView(
                    message = groupsError,
                    onRetry = onRetryLoadGroups,
                )
            }

            isLoadingGroups -> {
                repeat(2) {
                    GroupSkeletonCard()
                }
            }

            else -> {
                if (shown.isEmpty()) {
                    Text(
                        if (vm.groups.isEmpty()) {
                            "No groups yet. Create one to get started."
                        } else {
                            "No groups match \"$query\"."
                        }
                    )
                }
                shown.forEach { group ->
                    val members = group.memberIds.size
                    val count = vm.expensesIn(group.id).size
                    GroupCard(
                        name = group.name,
                        details = "$members member${if (members == 1) "" else "s"} · " +
                                "$count expense${if (count == 1) "" else "s"} · Total ${money(vm.groupTotal(group.id))}",
                        balance = balanceText(vm.myNet(group.id)),
                        balanceColor = balanceColor(vm.myNet(group.id)),
                        balanceDetail = balanceDetail(vm, group.id),
                    ) { onOpenGroup(group.id) }
                }
            }
        }
    }
}

@Composable
private fun SlowConnectionBanner(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFFF3F3F3),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 2.5.dp,
                color = Color(0xFF555555),
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = "Loading groups...",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1C1C1C),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Poor internet connection. This is taking longer than usual. Still trying...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF666666),
                )
            }
        }
    }
}

@Composable
private fun GroupSkeletonCard(modifier: Modifier = Modifier) {
    val barColor = Color(0xFFE5E5E5)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFDADADA)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.45f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(barColor)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(barColor)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.32f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(barColor)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.24f)
                    .height(12.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(barColor)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFFEDEDED))
            )
        }
    }
}

@Composable
private fun GroupsErrorView(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .border(1.5.dp, Color(0xFF333333), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "!",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF333333),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Something went wrong.\nTry again later.",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = Color(0xFF1C1C1C),
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = Color(0xFF777777),
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onRetry,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(6.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF222222),
                contentColor = Color.White,
            ),
        ) {
            Text(
                text = "Retry",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** "To Maya", or "Maya $32.00 · Leo $32.00" – who's behind the balance on the card. */
private fun balanceDetail(vm: AppViewModel, groupId: String): String? {
    val debts = vm.debts(groupId)
    val iOwe = debts.filter { it.fromId == vm.myId }
    val owedToMe = debts.filter { it.toId == vm.myId }
    return when {
        iOwe.size == 1 -> "To ${vm.firstName(iOwe.first().toId)}"
        iOwe.isNotEmpty() -> "To " + iOwe.joinToString(" · ") { "${vm.firstName(it.toId)} ${money(it.amount)}" }
        owedToMe.isNotEmpty() -> owedToMe.joinToString(" · ") { "${vm.firstName(it.fromId)} ${money(it.amount)}" }
        else -> null
    }
}

@SuppressLint("ViewModelConstructorInComposable")
@Preview
@Composable
fun GroupsScreenPreview() {
    GroupsScreen(
        vm = AppViewModel.preview(),
        onOpenGroup = {},
        onCreateGroup = {},
    )
}

@SuppressLint("ViewModelConstructorInComposable")
@Preview
@Composable
fun GroupsScreenSlowConnectionPreview() {
    GroupsScreen(
        vm = AppViewModel.preview(),
        onOpenGroup = {},
        onCreateGroup = {},
        isLoadingGroups = true,
        isSlowConnection = true,
    )
}

@SuppressLint("ViewModelConstructorInComposable")
@Preview
@Composable
fun GroupsScreenErrorPreview() {
    GroupsScreen(
        vm = AppViewModel.preview(),
        onOpenGroup = {},
        onCreateGroup = {},
        groupsError = "We couldn't load your groups.",
    )
}