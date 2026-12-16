package com.velo.spend.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.velo.spend.R
import com.velo.spend.ui.components.VeloBrandMark
import com.velo.spend.ui.components.VeloTonalButton

@Composable
fun LockScreen(
    expectedPin: String,
    biometricEnabled: Boolean,
    onRequestBiometric: () -> Unit,
    onUnlocked: () -> Unit
) {
    var entered by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        VeloBrandMark(size = 52.dp)
        Spacer(Modifier.height(16.dp))
        Text("Velo", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(6.dp))

        if (expectedPin.isEmpty()) {
            // Standalone Android Fingerprint / Device Credential Lock Screen
            Text(
                text = stringResource(R.string.lock_biometrics_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(36.dp))
            VeloTonalButton(
                onClick = onRequestBiometric,
                accent = true,
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
            ) {
                Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.lock_unlock_fingerprint), style = MaterialTheme.typography.titleMedium)
            }
        } else {
            Text(
                text = stringResource(if (error) R.string.lock_incorrect_pin else R.string.lock_enter_passcode),
                style = MaterialTheme.typography.bodyMedium,
                color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(28.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                repeat(4) { i ->
                    val filled = i < entered.length
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .clip(CircleShape)
                            .background(if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                            .border(0.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                }
            }

            Spacer(Modifier.height(36.dp))

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("BIO", "0", "DEL")
            )
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        row.forEach { key ->
                            Box(
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        error = false
                                        when (key) {
                                            "DEL" -> if (entered.isNotEmpty()) entered = entered.dropLast(1)
                                            "BIO" -> if (biometricEnabled) onRequestBiometric()
                                            else -> {
                                                if (entered.length < 4) {
                                                    entered += key
                                                    if (entered.length == 4) {
                                                        if (entered == expectedPin) {
                                                            onUnlocked()
                                                        } else {
                                                            error = true
                                                            entered = ""
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                when (key) {
                                    "DEL" -> Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = stringResource(R.string.cd_delete), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    "BIO" -> if (biometricEnabled) {
                                        Icon(Icons.Rounded.Fingerprint, contentDescription = stringResource(R.string.cd_biometric), tint = MaterialTheme.colorScheme.primary)
                                    }
                                    else -> Text(key, fontSize = 26.sp, fontWeight = FontWeight.Normal)
                                }
                            }
                        }
                    }
                }
            }

            if (biometricEnabled) {
                Spacer(Modifier.height(22.dp))
                TextButton(onClick = onRequestBiometric) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.lock_use_biometrics))
                }
            }
        }
    }
}
