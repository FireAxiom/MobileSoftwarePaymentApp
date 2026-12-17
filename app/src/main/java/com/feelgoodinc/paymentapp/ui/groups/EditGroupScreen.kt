package com.feelgoodinc.paymentapp.ui.groups

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.tooling.preview.Preview
import com.feelgoodinc.paymentapp.data.AppViewModel
import com.feelgoodinc.paymentapp.data.balanceText
import com.feelgoodinc.paymentapp.data.netText
import com.feelgoodinc.paymentapp.ui.components.AppScreen
import com.feelgoodinc.paymentapp.ui.components.AppTextField
import com.feelgoodinc.paymentapp.ui.components.ClickableRow
import com.feelgoodinc.paymentapp.ui.components.DangerButton
import com.feelgoodinc.paymentapp.ui.components.MissingScreen
import com.feelgoodinc.paymentapp.ui.components.PrimaryButton
import com.feelgoodinc.paymentapp.ui.components.SecondaryButton
import com.feelgoodinc.paymentapp.ui.components.SectionTitle
import com.feelgoodinc.paymentapp.ui.components.offlineState
import kotlin.math.abs

/**
 * 09 Edit group – name, description, image, members.
 * ADMIN ONLY: remove members (trash icon) and delete group. Both need a connection.
 */
@Composable
fun EditGroupScreen(
    vm: AppViewModel,
    groupId: String,
    onBack: () -> Unit,
    onInvite: () -> Unit,
    onGroupGone: () -> Unit,
) {
    val group = vm.group(groupId)
    if (group == null) {
        MissingScreen(onBack)
        return
    }
    var name by rememberSaveable { mutableStateOf(group.name) }
    var description by rememberSaveable { mutableStateOf(group.description) }
    var confirmDelete by remember { mutableStateOf(false) }
    val iAmAdmin = group.adminId == vm.myId
    val myNet = vm.myNet(groupId)
    val hasBalance = myNet != 0L

    AppScreen(
        title = "Edit group",
        onBack = onBack,
        actionText = "Cancel",
        onAction = onBack,
        offline = vm.offlineState(
            "Offline · Changes pending",
            "Changes are kept on this device when you save. Connect to remove members or delete the group.",
        ),
    ) {
        AppTextField(name, { name = it }, "Group name")
        AppTextField(description, { description = it }, "Description")
        ClickableRow("Group image", trailing = "Change")

        SectionTitle("Members")
        group.memberIds.forEach { id ->
            val user = vm.user(id)
            // Removing someone who still owes or is owed money would break the group's balances.
            val canRemove = vm.canRemoveMember(groupId, id)
            ClickableRow(
                title = if (id == vm.myId) "${user.name} (you)" else user.name,
                subtitle = if (iAmAdmin && id != group.adminId && !canRemove) {
                    "${netText(vm.netBalance(groupId, id))} · settle up before removing"
                } else {
                    user.email
                },
                trailingContent = {
                    when {
                        id == group.adminId -> Text("Admin")
                        iAmAdmin -> Row (
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Member")
                            IconButton(onClick = { vm.removeMember(groupId, id) }, enabled = vm.isOnline && canRemove) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove ${user.name}")
                            }
                        }
                        else -> Text("Member")
                    }
                },
            )
        }
        SecondaryButton("+ Invite people", onClick = onInvite)
        PrimaryButton("Save changes", enabled = name.isNotBlank()) {
            vm.updateGroup(groupId, name, description)
            onBack()
        }

        if (iAmAdmin) {
            SecondaryButton("Delete group", enabled = vm.isOnline) { confirmDelete = true }
        } else {
            SecondaryButton("Leave group", enabled = !hasBalance) {
                vm.leaveGroup(groupId)
                onGroupGone()
            }
            if (hasBalance) {
                Text(
                    "Leave group is unavailable while you have an outstanding balance (${balanceText(myNet)}).",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${group.name}?") },
            text = { Text("This removes the group and all its expenses for everyone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    vm.deleteGroup(groupId)
                    onGroupGone()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@SuppressLint("ViewModelConstructorInComposable")
@Preview
@Composable
fun EditGroupScreenPreview() {
    EditGroupScreen(
        vm = AppViewModel.preview(),
        groupId = "g1",
        onBack = {},
        onInvite = {},
        onGroupGone = {},
    )
}