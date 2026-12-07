package com.example.myapplication.ui.groups

import android.annotation.SuppressLint
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import com.example.myapplication.data.AppViewModel
import com.example.myapplication.ui.components.AppScreen
import com.example.myapplication.ui.components.AppTextField
import com.example.myapplication.ui.components.ImagePickerBox
import com.example.myapplication.ui.components.PrimaryButton
import com.example.myapplication.ui.components.copyToAppStorage
import com.example.myapplication.ui.components.offlineState

/** 08 Create group – create the group, then continue to 12 Invite people. */
@Composable
fun CreateGroupScreen(
    vm: AppViewModel,
    onCancel: () -> Unit,
    onCreated: (groupId: String) -> Unit,
) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var imageUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    AppScreen(
        title = "Create group",
        onBack = onCancel,
        actionText = "Cancel",
        onAction = onCancel,
        offline = vm.offlineState("Offline · Group creation pending", "Draft kept on this device. Will retry when online."),
    ) {
        ImagePickerBox(imageUri, { imageUri = it }, label = "+ Add group image (optional)")
        AppTextField(name, { name = it }, "Group name")
        AppTextField(description, { description = it }, "Description (optional)")
        PrimaryButton("Create group & invite people", enabled = name.isNotBlank()) {
            val storedImage = imageUri?.let { copyToAppStorage(context, it) }
            onCreated(vm.createGroup(name, description, storedImage?.toString()))
        }
    }
}

@SuppressLint("ViewModelConstructorInComposable")
@Preview
@Composable
fun CreateGroupScreenPreview() {
    CreateGroupScreen(vm = AppViewModel(), onCancel = {}, onCreated = {})
}