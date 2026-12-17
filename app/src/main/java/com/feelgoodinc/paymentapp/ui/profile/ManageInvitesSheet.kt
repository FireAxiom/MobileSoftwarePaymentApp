package com.feelgoodinc.paymentapp.ui.profile

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import com.feelgoodinc.paymentapp.data.AppViewModel
import com.feelgoodinc.paymentapp.ui.components.ClickableRow
import com.feelgoodinc.paymentapp.ui.components.OfflineBanner
import com.feelgoodinc.paymentapp.ui.components.OverlaySheet
import com.feelgoodinc.paymentapp.ui.components.offlineState

/** 25 · Manage invites – pop-up over 25 Profile with the pending invites I sent, in all my groups. */
@Composable
fun ManageInvitesSheet(vm: AppViewModel, onClose: () -> Unit) {
    var resent by remember { mutableStateOf(setOf<String>()) }

    OverlaySheet(title = "Manage invites", onDismiss = onClose) {
        vm.offlineState(message = "Changes to your invites are kept on this device.")
            ?.let { OfflineBanner(it) }
        if (vm.sentInvites.isEmpty()) Text("No pending invitations. Invite people from a group.")
        vm.sentInvites.forEach { invite ->
            ClickableRow(
                title = invite.email,
                subtitle = invite.groupName,
                trailingContent = {
                    Row {
                        // Only members can invite, so there is no Resend for a group I have left.
                        if (vm.group(invite.groupId) != null) {
                            TextButton(onClick = {
                                vm.sendInvite(invite.groupId, invite.email)
                                resent = resent + invite.id
                            }) {
                                Text(if (invite.id in resent) "Sent" else "Resend")
                            }
                        }
                        TextButton(onClick = { vm.cancelInvite(invite.id) }) {
                            Text("Cancel", color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
            )
        }
    }
}

@SuppressLint("ViewModelConstructorInComposable")
@Preview(showBackground = true)
@Composable
fun ManageInvitesSheetPreview() {
    MaterialTheme {
        ManageInvitesSheet(vm = AppViewModel.preview(), onClose = {})
    }
}
