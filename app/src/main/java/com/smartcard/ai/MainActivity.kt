package com.smartcard.ai

import android.os.Bundle
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import com.smartcard.ai.ui.components.SmartCardLogo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.smartcard.ai.ui.navigation.NavGraph
import com.smartcard.ai.ui.theme.SmartCardAITheme

class MainActivity : FragmentActivity() {
    private var isUnlocked by mutableStateOf(false)
    private val security get() = (application as SmartCardApp).container.securityManager

    override fun onStop() {
        if (security.available && security.isPinSet()) isUnlocked = false
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as SmartCardApp
        val securityManager = app.container.securityManager
        isUnlocked = securityManager.available && !securityManager.isPinSet()
        if (securityManager.available && securityManager.isPinSet()) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }

        setContent {
            SmartCardAITheme {
                val screens = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (!securityManager.available) {
                        Text("Secure storage is unavailable. Restart your phone and try again. Your cards have not been deleted.",
                            Modifier.padding(32.dp))
                    } else if (!isUnlocked) {
                        PinLockScreen(
                            allowBiometric = securityManager.isBiometricEnabled() && securityManager.canAuthenticateWithBiometrics(),
                            onPinEntered = { pin ->
                                if (securityManager.verifyPin(pin)) {
                                    isUnlocked = true
                                } else {
                                    val seconds = securityManager.retrySeconds()
                                    Toast.makeText(this@MainActivity, if (seconds > 0) "Try again in $seconds seconds" else "Incorrect PIN", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onBiometricRequested = {
                                if (securityManager.isBiometricEnabled() && securityManager.canAuthenticateWithBiometrics()) {
                                    securityManager.authenticateWithBiometrics(
                                        activity = this@MainActivity,
                                        onSuccess = {
                                            if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) isUnlocked = true
                                        },
                                        onError = { msg -> Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show() }
                                    )
                                }
                            }
                        )
                    } else {
                        screens.SaveableStateProvider("unlocked") {
                            NavGraph(container = app.container)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PinLockScreen(
    allowBiometric: Boolean,
    onPinEntered: (String) -> Unit,
    onBiometricRequested: () -> Unit
) {
    var pin by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        if (allowBiometric) onBiometricRequested()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()).padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SmartCardLogo(Modifier.width(216.dp))

            Text(
                text = "App locked",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "Enter your PIN to view stored cards",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            PinField("4-digit PIN", pin) {
                pin = it
                if (pin.length == 4) {
                    onPinEntered(pin)
                    pin = ""
                }
            }

            if (allowBiometric) TextButton(onClick = onBiometricRequested) {
                Text("Use biometrics")
            }
        }
    }
}

@Composable
internal fun PinField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) onChange(it) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth()
    )
}
