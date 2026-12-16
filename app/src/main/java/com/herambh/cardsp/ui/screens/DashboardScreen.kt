package com.herambh.cardsp.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herambh.cardsp.audio.preferredRoute
import com.herambh.cardsp.data.BuiltInProfiles
import com.herambh.cardsp.ui.CarDspViewModel
import com.herambh.cardsp.ui.components.AutomotiveCard
import com.herambh.cardsp.ui.components.EqCurveCanvas
import com.herambh.cardsp.ui.components.ParameterSlider
import com.herambh.cardsp.ui.components.StatusPill
import com.herambh.cardsp.ui.theme.AutomotiveColors
import kotlin.math.abs

@Composable
fun DashboardScreen(
    viewModel: CarDspViewModel,
    onOpenEqualizer: () -> Unit,
    onOpenProfiles: () -> Unit
) {
    val persisted by viewModel.persistedState.collectAsState()
    val dspStatus by viewModel.dspStatus.collectAsState()
    val routes by viewModel.routes.collectAsState()
    val params = persisted.activeParameters

    val allProfiles = BuiltInProfiles.ALL + persisted.customProfiles
    val activeProfile = allProfiles.firstOrNull { it.id == persisted.activeProfileId } ?: BuiltInProfiles.CUSTOM_DEFAULT
    val isTrulyActive = dspStatus.effectAttached && dspStatus.effectEnabled && dspStatus.hasControl

    val preferred = routes.preferredRoute()
    val deviceName = preferred?.userDisplayName() ?: "Detecting..."
    val hasBt = preferred?.isBluetoothA2dp == true
    val hasUsb = preferred?.isUsbAudio == true
    var showGainControls by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (dspStatus.lastError != null) {
            item {
                AutomotiveCard(borderColor = AutomotiveColors.AlertRed) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = AutomotiveColors.AlertRed)
                        Text(
                            text = dspStatus.lastError!!,
                            color = AutomotiveColors.AlertRed,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Master Sound Control Card
        item {
            val borderColor = when {
                isTrulyActive -> AutomotiveColors.ActiveGreen
                persisted.dspEnabled -> AutomotiveColors.WarningAmber
                else -> AutomotiveColors.BorderSubtle
            }
            val pillColor = when {
                isTrulyActive -> AutomotiveColors.ActiveGreen
                persisted.dspEnabled -> AutomotiveColors.WarningAmber
                else -> AutomotiveColors.TextSecondary
            }
            val pillLabel = when {
                isTrulyActive -> "ACTIVE"
                persisted.dspEnabled -> "STARTING"
                else -> "OFF"
            }

            AutomotiveCard(borderColor = borderColor) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PowerSettingsNew,
                            contentDescription = "DSP Power",
                            modifier = Modifier.size(28.dp),
                            tint = if (isTrulyActive) AutomotiveColors.ActiveGreen else AutomotiveColors.TextSecondary
                        )
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "SonicDrive DSP",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AutomotiveColors.TextPrimary
                                )
                                StatusPill(text = pillLabel, color = pillColor)
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${activeProfile.name} • ${activeProfile.category}",
                                fontSize = 13.sp,
                                color = AutomotiveColors.PrimaryCyan,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    Switch(
                        checked = persisted.dspEnabled,
                        onCheckedChange = { viewModel.setDspEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AutomotiveColors.Background,
                            checkedTrackColor = AutomotiveColors.ActiveGreen
                        )
                    )
                }

                Spacer(Modifier.height(12.dp))
                EqCurveCanvas(bandsDb = params.eqBandsDb, modifier = Modifier.height(84.dp))
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val routeIcon = when {
                        hasUsb -> Icons.Default.Usb
                        hasBt -> Icons.Default.BluetoothAudio
                        else -> Icons.Default.Speaker
                    }
                    Icon(
                        imageVector = routeIcon,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = if (hasBt || hasUsb) AutomotiveColors.PrimaryCyan else AutomotiveColors.TextSecondary
                    )
                    Text(
                        text = when {
                            hasUsb -> "Playing via USB • $deviceName"
                            hasBt -> "Playing via Bluetooth • $deviceName"
                            else -> "Playing on $deviceName • Connect car Bluetooth or USB"
                        },
                        fontSize = 12.sp,
                        color = AutomotiveColors.TextSecondary
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenProfiles,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            Icons.Default.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = AutomotiveColors.PrimaryCyan
                        )
                        Spacer(Modifier.padding(horizontal = 3.dp))
                        Text("Modes", color = AutomotiveColors.PrimaryCyan, fontSize = 13.sp)
                    }
                    Button(
                        onClick = onOpenEqualizer,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AutomotiveColors.SurfaceVariant)
                    ) {
                        Icon(
                            Icons.Default.Equalizer,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = AutomotiveColors.PrimaryCyan
                        )
                        Spacer(Modifier.padding(horizontal = 3.dp))
                        Text("Equalizer", color = AutomotiveColors.PrimaryCyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Essential Tone & Balance Card
        item {
            AutomotiveCard(title = "Quick Tone & Balance") {
                ParameterSlider(
                    label = "Bass",
                    subtitle = "Deep lows & kick punch",
                    value = params.bassDb,
                    valueRange = -12f..12f,
                    valueFormatted = "${"%+.1f".format(params.bassDb)} dB",
                    trailingActionLabel = if (abs(params.bassDb) > 0.05f) "Reset" else null,
                    onTrailingAction = { viewModel.updateParameters { it.copy(bassDb = 0f) } },
                    onValueChange = { v -> viewModel.updateParameters { it.copy(bassDb = v) } }
                )
                ParameterSlider(
                    label = "Midrange",
                    subtitle = "Vocals & instruments",
                    value = params.midDb,
                    valueRange = -12f..12f,
                    valueFormatted = "${"%+.1f".format(params.midDb)} dB",
                    trailingActionLabel = if (abs(params.midDb) > 0.05f) "Reset" else null,
                    onTrailingAction = { viewModel.updateParameters { it.copy(midDb = 0f) } },
                    onValueChange = { v -> viewModel.updateParameters { it.copy(midDb = v) } }
                )
                ParameterSlider(
                    label = "Treble",
                    subtitle = "Clarity & crisp highs",
                    value = params.trebleDb,
                    valueRange = -12f..12f,
                    valueFormatted = "${"%+.1f".format(params.trebleDb)} dB",
                    trailingActionLabel = if (abs(params.trebleDb) > 0.05f) "Reset" else null,
                    onTrailingAction = { viewModel.updateParameters { it.copy(trebleDb = 0f) } },
                    onValueChange = { v -> viewModel.updateParameters { it.copy(trebleDb = v) } }
                )
                ParameterSlider(
                    label = "Left / Right Balance",
                    subtitle = "Center stage for driver seat",
                    value = params.balanceLeftRight,
                    valueRange = -1f..1f,
                    valueFormatted = when {
                        params.balanceLeftRight < -0.05f -> "L ${"%.0f".format(-params.balanceLeftRight * 100)}%"
                        params.balanceLeftRight > 0.05f -> "R ${"%.0f".format(params.balanceLeftRight * 100)}%"
                        else -> "Center"
                    },
                    trailingActionLabel = if (abs(params.balanceLeftRight) > 0.05f) "Center" else null,
                    onTrailingAction = { viewModel.updateParameters { it.copy(balanceLeftRight = 0f) } },
                    onValueChange = { v -> viewModel.updateParameters { it.copy(balanceLeftRight = v) } }
                )

                Spacer(Modifier.height(4.dp))
                HorizontalDivider(color = AutomotiveColors.BorderSubtle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showGainControls = !showGainControls }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Preamp & Output Level",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = AutomotiveColors.TextSecondary
                    )
                    Icon(
                        imageVector = if (showGainControls) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = AutomotiveColors.TextSecondary
                    )
                }

                AnimatedVisibility(visible = showGainControls) {
                    Column {
                        ParameterSlider(
                            label = "Input Preamp",
                            subtitle = "Headroom guard before EQ",
                            value = params.inputGainDb,
                            valueRange = -15f..12f,
                            valueFormatted = "${"%+.1f".format(params.inputGainDb)} dB",
                            onValueChange = { v -> viewModel.updateParameters { it.copy(inputGainDb = v) } }
                        )
                        ParameterSlider(
                            label = "Output Gain",
                            subtitle = "Final volume trim",
                            value = params.outputGainDb,
                            valueRange = -15f..12f,
                            valueFormatted = "${"%+.1f".format(params.outputGainDb)} dB",
                            onValueChange = { v -> viewModel.updateParameters { it.copy(outputGainDb = v) } }
                        )
                    }
                }
            }
        }
    }
}
