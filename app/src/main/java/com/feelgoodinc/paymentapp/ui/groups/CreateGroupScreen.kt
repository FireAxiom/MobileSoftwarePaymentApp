package com.feelgoodinc.paymentapp.ui.groups

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.feelgoodinc.paymentapp.data.AppViewModel
import com.feelgoodinc.paymentapp.ui.components.AppScreen
import com.feelgoodinc.paymentapp.ui.components.AppTextField
import com.feelgoodinc.paymentapp.ui.components.Placeholder
import com.feelgoodinc.paymentapp.ui.components.PrimaryButton
import com.feelgoodinc.paymentapp.ui.components.offlineState

/** 08 Create group – create the group, then continue to 12 Invite people. */
@Composable
fun CreateGroupScreen(
    vm: AppViewModel,
    onCancel: () -> Unit,
    onCreated: (groupId: String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }

    AppScreen(
        title = "Create group",
        onBack = onCancel,
        actionText = "Cancel",
        onAction = onCancel,
        offline = vm.offlineState("Offline · Group creation pending", "The group is kept on this device when you create it."),
    ) {
        Placeholder("+ Add group image (optional)", 100.dp)
        AppTextField(name, { name = it }, "Group name")
        AppTextField(description, { description = it }, "Description (optional)")
        PrimaryButton("Create group & invite people", enabled = name.isNotBlank()) {
            onCreated(vm.createGroup(name, description))
        }
    }
}

@SuppressLint("ViewModelConstructorInComposable")
@Preview
@Composable
fun CreateGroupScreenPreview() {
    CreateGroupScreen(
        vm = AppViewModel.preview(),
        onCancel = {},
        onCreated = {},
    )
}