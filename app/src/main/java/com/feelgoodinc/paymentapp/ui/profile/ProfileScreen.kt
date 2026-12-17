package com.feelgoodinc.paymentapp.ui.profile

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.feelgoodinc.paymentapp.data.AppViewModel
import com.feelgoodinc.paymentapp.ui.components.AppScreen
import com.feelgoodinc.paymentapp.ui.components.ClickableRow
import com.feelgoodinc.paymentapp.ui.components.Placeholder
import com.feelgoodinc.paymentapp.ui.components.SecondaryButton
import com.feelgoodinc.paymentapp.ui.components.SectionTitle

/** 25 Profile tab – settings, account, invites, log out. */
@Composable
fun ProfileScreen(
    vm: AppViewModel,
    onAppSettings: () -> Unit,
    onAccountSettings: () -> Unit,
    onLogOut: () -> Unit,
) {
    // Manage invites is a pop-up, not a navigation destination.
    var showInvites by rememberSaveable { mutableStateOf(false) }

    AppScreen(title = "Profile") {
        Placeholder("Profile photo", 100.dp)
        Text(vm.currentUser.name, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.align(Alignment.Start))
        Text(vm.currentUser.email, modifier = Modifier.align(Alignment.Start))

        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
        )
        {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp))
            {
                SectionTitle("Your account")
                ClickableRow("App & notification settings", trailing = "›", onClick = onAppSettings)
                ClickableRow("Account settings", trailing = "›", onClick = onAccountSettings)
                ClickableRow("Manage invites", "${vm.sentInvites.size} pending", "›") { showInvites = true }
            }
        }
        SecondaryButton("Log out", onClick = onLogOut)
    }

    if (showInvites) {
        ManageInvitesSheet(vm, onClose = { showInvites = false })
    }
}

@SuppressLint("ViewModelConstructorInComposable")
@Preview
@Composable
fun ProfileScreenPreview() {
    ProfileScreen(
        vm = AppViewModel.preview(),
        onAppSettings = {},
        onAccountSettings = {},
        onLogOut = {},
    )
}
