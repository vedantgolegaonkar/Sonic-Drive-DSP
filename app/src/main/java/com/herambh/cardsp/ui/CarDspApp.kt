package com.herambh.cardsp.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herambh.cardsp.R
import com.herambh.cardsp.audio.preferredRoute
import com.herambh.cardsp.ui.screens.DashboardScreen
import com.herambh.cardsp.ui.screens.EqualizerScreen
import com.herambh.cardsp.ui.screens.ProfilesScreen
import com.herambh.cardsp.ui.theme.AutomotiveColors

private enum class AppTab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Default.Home),
    Equalizer("Equalizer", Icons.Default.Equalizer),
    Profiles("Profiles", Icons.Default.Tune)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CarDspApp(viewModel: CarDspViewModel) {
    var selectedTab by remember { mutableStateOf(AppTab.Home) }
    val persisted by viewModel.persistedState.collectAsState()
    val dspStatus by viewModel.dspStatus.collectAsState()
    val routes by viewModel.routes.collectAsState()
    val deviceName = routes.preferredRoute()?.userDisplayName() ?: "Detecting..."

    val isTrulyActive = dspStatus.effectAttached && dspStatus.effectEnabled && dspStatus.hasControl
    val statusColor = when {
        isTrulyActive -> AutomotiveColors.ActiveGreen
        persisted.dspEnabled -> AutomotiveColors.WarningAmber
        else -> AutomotiveColors.TextSecondary
    }
    val statusText = when {
        isTrulyActive -> "Sound Active • $deviceName"
        persisted.dspEnabled -> "Starting • $deviceName"
        else -> "Bypassed • $deviceName"
    }

    Scaffold(
        containerColor = AutomotiveColors.Background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = AutomotiveColors.Surface
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_app_logo),
                                contentDescription = "SonicDrive DSP logo",
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(9.dp))
                            )
                            Column {
                                Text(
                                    text = "SonicDrive DSP",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AutomotiveColors.TextPrimary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(statusColor)
                                    )
                                    Text(
                                        text = statusText,
                                        fontSize = 11.sp,
                                        color = statusColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                )
                HorizontalDivider(color = AutomotiveColors.BorderSubtle, thickness = 1.dp)
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = AutomotiveColors.BorderSubtle, thickness = 1.dp)
                NavigationBar(containerColor = AutomotiveColors.Surface) {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = AutomotiveColors.PrimaryCyan,
                                selectedTextColor = AutomotiveColors.PrimaryCyan,
                                indicatorColor = AutomotiveColors.PrimaryCyan.copy(alpha = 0.15f),
                                unselectedIconColor = AutomotiveColors.TextSecondary,
                                unselectedTextColor = AutomotiveColors.TextSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedTab) {
                AppTab.Home -> DashboardScreen(
                    viewModel = viewModel,
                    onOpenEqualizer = { selectedTab = AppTab.Equalizer },
                    onOpenProfiles = { selectedTab = AppTab.Profiles }
                )
                AppTab.Equalizer -> EqualizerScreen(
                    viewModel = viewModel,
                    onOpenProfiles = { selectedTab = AppTab.Profiles }
                )
                AppTab.Profiles -> ProfilesScreen(viewModel = viewModel)
            }
        }
    }
}
