package com.herambh.cardsp.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herambh.cardsp.data.BuiltInProfiles
import com.herambh.cardsp.ui.CarDspViewModel
import com.herambh.cardsp.ui.components.AutomotiveCard
import com.herambh.cardsp.ui.components.EqCurveCanvas
import com.herambh.cardsp.ui.components.ParameterSlider
import com.herambh.cardsp.ui.components.StatusPill
import com.herambh.cardsp.ui.components.VerticalEqBandFaders
import com.herambh.cardsp.ui.theme.AutomotiveColors

@Composable
fun EqualizerScreen(
    viewModel: CarDspViewModel,
    onOpenProfiles: () -> Unit
) {
    val persisted by viewModel.persistedState.collectAsState()
    val params = persisted.activeParameters
    val allProfiles = BuiltInProfiles.ALL + persisted.customProfiles
    val activeProfile = allProfiles.firstOrNull { it.id == persisted.activeProfileId } ?: BuiltInProfiles.CUSTOM_DEFAULT

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AutomotiveCard(
                title = "10-Band Graphic Equalizer",
                headerTrailing = {
                    StatusPill(text = activeProfile.name, color = AutomotiveColors.PrimaryCyan)
                }
            ) {
                EqCurveCanvas(bandsDb = params.eqBandsDb, modifier = Modifier.height(82.dp))
                Spacer(Modifier.height(14.dp))
                VerticalEqBandFaders(
                    bandsDb = params.eqBandsDb,
                    onBandChange = { index, value -> viewModel.setEqBand(index, value) }
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Drag faders to shape sound • Double-tap any band to zero",
                    fontSize = 11.sp,
                    color = AutomotiveColors.TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenProfiles,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Change Profile", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { viewModel.resetEqFlat() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Reset Flat", fontSize = 12.sp)
                    }
                }
            }
        }

        item {
            AutomotiveCard(title = "Speaker Protection & Dynamics") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Distortion Guard (Limiter)", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text(
                            "Prevents speaker clipping during heavy bass boosts",
                            fontSize = 12.sp,
                            color = AutomotiveColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = params.limiterEnabled,
                        onCheckedChange = { en -> viewModel.updateParameters { it.copy(limiterEnabled = en) } },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AutomotiveColors.Background,
                            checkedTrackColor = AutomotiveColors.ActiveGreen
                        )
                    )
                }
                AnimatedVisibility(visible = params.limiterEnabled) {
                    Column {
                        Spacer(Modifier.height(6.dp))
                        ParameterSlider(
                            label = "Ceiling Threshold",
                            value = params.limiterThresholdDb,
                            valueRange = -6f..-0.1f,
                            valueFormatted = "${"%.1f".format(params.limiterThresholdDb)} dBFS",
                            onValueChange = { v -> viewModel.updateParameters { it.copy(limiterThresholdDb = v) } }
                        )
                        ParameterSlider(
                            label = "Recovery Speed",
                            value = params.limiterReleaseMs,
                            valueRange = 20f..300f,
                            valueFormatted = "${"%.0f".format(params.limiterReleaseMs)} ms",
                            onValueChange = { v -> viewModel.updateParameters { it.copy(limiterReleaseMs = v) } }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dynamic Volume Balance", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text(
                            "Keeps quiet details clear & loud peaks smooth on the road",
                            fontSize = 12.sp,
                            color = AutomotiveColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = params.mbcEnabled,
                        onCheckedChange = { en -> viewModel.updateParameters { it.copy(mbcEnabled = en) } },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AutomotiveColors.Background,
                            checkedTrackColor = AutomotiveColors.ActiveGreen
                        )
                    )
                }
                AnimatedVisibility(visible = params.mbcEnabled) {
                    Column {
                        Spacer(Modifier.height(6.dp))
                        ParameterSlider(
                            label = "Compression Threshold",
                            value = params.mbcThresholdDb,
                            valueRange = -30f..-2f,
                            valueFormatted = "${"%.1f".format(params.mbcThresholdDb)} dB",
                            onValueChange = { v -> viewModel.updateParameters { it.copy(mbcThresholdDb = v) } }
                        )
                        ParameterSlider(
                            label = "Compression Ratio",
                            value = params.mbcRatio,
                            valueRange = 1.2f..8f,
                            valueFormatted = "${"%.1f".format(params.mbcRatio)} : 1",
                            onValueChange = { v -> viewModel.updateParameters { it.copy(mbcRatio = v) } }
                        )
                    }
                }
            }
        }
    }
}
