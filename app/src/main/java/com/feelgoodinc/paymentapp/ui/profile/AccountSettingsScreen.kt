package com.feelgoodinc.paymentapp.ui.profile

import android.annotation.SuppressLint
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import com.feelgoodinc.paymentapp.data.AppViewModel
import com.feelgoodinc.paymentapp.ui.components.AppScreen
import com.feelgoodinc.paymentapp.ui.components.AppTextField
import com.feelgoodinc.paymentapp.ui.components.ClickableRow
import com.feelgoodinc.paymentapp.ui.components.PrimaryButton
import com.feelgoodinc.paymentapp.ui.components.SectionTitle
import com.feelgoodinc.paymentapp.ui.components.offlineState

/** 28 Account settings. Save → 25 Profile. Delete account requires all balances settled. */
@Composable
fun AccountSettingsScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onAccountDeleted: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(vm.currentUser.name) }
    var email by rememberSaveable { mutableStateOf(vm.currentUser.email) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    AppScreen(
        title = "Account settings",
        onBack = onBack,
        offline = vm.offlineState("Offline · Changes pending", "Changes are kept on this device when you save."),
    ) {
        AppTextField(name, { name = it }, "Full name")
        AppTextField(email, { email = it }, "Email address", keyboardType = KeyboardType.Email)
        ClickableRow("Change password", "Last updated Oct 1, 2026", "›")
        ClickableRow("Payment method", "•••• 7344", "›")
        ClickableRow("Profile photo", trailing = "Change")
        PrimaryButton("Save account changes", enabled = name.isNotBlank() && email.isNotBlank()) {
            vm.updateAccount(name.trim(), email.trim())
            onBack()
        }

        SectionTitle("Account management")
        ClickableRow("Delete account", "Settle all balances before deleting.", "›") {
            if (vm.allSettled()) confirmDelete = true
            else deleteError = "You still have open balances. Settle all balances before deleting your account."
        }
        deleteError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete account?") },
            text = { Text("Deleting accounts isn't available in this version yet. You'll be logged out, but your account and data are kept.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onAccountDeleted()
                }) { Text("Log out") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@SuppressLint("ViewModelConstructorInComposable")
@Preview
@Composable
fun AccountSettingsScreenPreview() {
    AccountSettingsScreen(
        vm = AppViewModel.preview(),
        onBack = {},
        onAccountDeleted = {},
    )
}
