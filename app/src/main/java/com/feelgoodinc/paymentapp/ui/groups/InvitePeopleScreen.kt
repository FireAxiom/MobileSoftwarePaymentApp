package com.feelgoodinc.paymentapp.ui.groups

import android.annotation.SuppressLint
import android.content.ClipData
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import com.feelgoodinc.paymentapp.data.AppViewModel
import com.feelgoodinc.paymentapp.ui.components.AppScreen
import com.feelgoodinc.paymentapp.ui.components.AppTextField
import com.feelgoodinc.paymentapp.ui.components.ClickableRow
import com.feelgoodinc.paymentapp.ui.components.MissingScreen
import com.feelgoodinc.paymentapp.ui.components.PrimaryButton
import com.feelgoodinc.paymentapp.ui.components.SecondaryButton
import com.feelgoodinc.paymentapp.ui.components.SectionTitle
import com.feelgoodinc.paymentapp.ui.components.offlineState
import kotlinx.coroutines.launch

/** 12 Invite people – email invite, copy link, pending invitations, Done → 07. */
@Composable
fun InvitePeopleScreen(
    vm: AppViewModel,
    groupId: String,
    onBack: () -> Unit,
    onDone: () -> Unit,
) {
    // Keep this group's pending invitations live while the screen is open.
    DisposableEffect(groupId) {
        val stop = vm.watchPendingInvites(groupId)
        onDispose { stop() }
    }
    val group = vm.group(groupId)
    if (group == null) {
        MissingScreen(onBack)
        return
    }
    var email by rememberSaveable { mutableStateOf("") }
    var copied by remember { mutableStateOf(false) }
    var resent by remember { mutableStateOf(setOf<String>()) }
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val link = "https://example.com/join/${group.id}" // placeholder link

    AppScreen(
        title = "Invite people",
        onBack = onBack,
        offline = vm.offlineState("Offline · Invite pending", "Invites are kept on this device. Will send when online."),
    ) {
        Text(group.name, style = MaterialTheme.typography.titleMedium)
        Text("Invite by email, or share a group invitation link.")
        AppTextField(email, { email = it }, "Email address", keyboardType = KeyboardType.Email)
        val error = if (email.isBlank()) null else vm.inviteError(groupId, email)
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        PrimaryButton("Send invitation", enabled = email.isNotBlank() && error == null) {
            vm.sendInvite(groupId, email)
            email = ""
        }

        SectionTitle("Group invitation link")
        ClickableRow(link, trailing = if (copied) "Copied" else "Copy") {
            scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Invite link", link))) }
            copied = true
        }

        SectionTitle("Pending invitations")
        val pending = vm.pendingInvites.filter { it.groupId == groupId }
        if (pending.isEmpty()) Text("No pending invitations.")
        pending.forEach { invite ->
            ClickableRow(
                title = invite.email,
                subtitle = "Pending · invited by ${vm.firstName(invite.fromUserId)}",
                trailingContent = {
                    TextButton(onClick = {
                        vm.sendInvite(groupId, invite.email)
                        resent = resent + invite.id
                    }) {
                        Text(if (invite.id in resent) "Sent" else "Resend")
                    }
                },
            )
        }
        SecondaryButton("Done — back to group", onClick = onDone)
    }
}

@SuppressLint("ViewModelConstructorInComposable")
@Preview
@Composable
fun InvitePeopleScreenPreview() {
    InvitePeopleScreen(
        vm = AppViewModel.preview(),
        groupId = "g1",
        onBack = {},
        onDone = {},
    )
}