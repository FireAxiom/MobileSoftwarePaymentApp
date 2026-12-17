package com.feelgoodinc.paymentapp.ui.auth

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import com.feelgoodinc.paymentapp.data.AppViewModel
import com.feelgoodinc.paymentapp.data.isValidEmail
import com.feelgoodinc.paymentapp.ui.components.AppScreen
import com.feelgoodinc.paymentapp.ui.components.AppTextField
import com.feelgoodinc.paymentapp.ui.components.PrimaryButton
import com.feelgoodinc.paymentapp.ui.components.SecondaryButton
import com.feelgoodinc.paymentapp.ui.components.offlineState

/** 02 Log in – existing account, authenticated with Firebase Auth. */
@Composable
fun LoginScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onLoggedIn: () -> Unit,
    onSwitchToSignUp: () -> Unit,
) {
    var email by rememberSaveable { mutableStateOf(vm.currentUser.email) }
    var password by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var resetSent by rememberSaveable { mutableStateOf(false) }
    // Log in was tapped offline: it is sent as soon as the connection is back.
    var waitingToRetry by rememberSaveable { mutableStateOf(false) }

    fun submit() {
        error = null
        resetSent = false
        when {
            email.isBlank() || password.isBlank() -> error = "Please enter your email and password."
            !vm.isOnline -> waitingToRetry = true
            !vm.isAuthLoading -> vm.logIn(email, password) { loginError ->
                if (loginError == null) onLoggedIn() else error = loginError
            }
        }
    }

    fun resetPassword() {
        error = null
        resetSent = false
        when {
            !isValidEmail(email) -> error = "Enter your email above, then tap Forgot password again."
            !vm.isOnline -> error = "You're offline. Connect to reset your password."
            !vm.isAuthLoading -> vm.sendPasswordReset(email) { resetError ->
                if (resetError == null) resetSent = true else error = resetError
            }
        }
    }

    LaunchedEffect(vm.isOnline) {
        if (vm.isOnline && waitingToRetry) {
            waitingToRetry = false
            submit()
        }
    }

    AppScreen(
        title = "Welcome back",
        onBack = onBack,
        offline = vm.offlineState(
            title = if (waitingToRetry) "Offline · Login pending" else "Offline",
            message = if (waitingToRetry) "You'll be logged in when the connection is back." else "Not logged in yet. Tap Log in to send it when you're back online.",
            lastSynced = "Not yet",
        ),
    ) {
        Text("Log in to see your groups and balances.")
        AppTextField(email, { email = it; waitingToRetry = false }, "Email", keyboardType = KeyboardType.Email)
        AppTextField(password, { password = it; waitingToRetry = false }, "Password", keyboardType = KeyboardType.Password, isPassword = true)
        // 02 · Forgot password: an action, not a screen. The new password is chosen on Firebase's web page.
        TextButton(onClick = { resetPassword() }) { Text("Forgot password?") }
        if (resetSent) Text("If an account exists for that email, we've sent a link to reset your password. Check your spam folder too.")
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        PrimaryButton("Log in") { submit() }
        SecondaryButton(text = "New here? Sign up", modifier = Modifier.fillMaxWidth(), onClick = onSwitchToSignUp)
    }
}

@SuppressLint("ViewModelConstructorInComposable")
@Preview
@Composable
fun LoginScreenPreview() {
    LoginScreen(
        vm = AppViewModel.preview(),
        onBack = {},
        onLoggedIn = {},
        onSwitchToSignUp = {}
    )
}