package com.herambh.cardsp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.herambh.cardsp.data.BuiltInProfiles
import com.herambh.cardsp.data.DspProfile
import com.herambh.cardsp.ui.CarDspViewModel
import com.herambh.cardsp.ui.components.StatusPill
import com.herambh.cardsp.ui.theme.AutomotiveColors

@Composable
fun ProfilesScreen(viewModel: CarDspViewModel) {
    val persisted by viewModel.persistedState.collectAsState()
    val allProfiles = BuiltInProfiles.ALL + persisted.customProfiles
    val activeProfile = allProfiles.firstOrNull { it.id == persisted.activeProfileId } ?: BuiltInProfiles.CUSTOM_DEFAULT
    var showSaveDialog by remember { mutableStateOf(false) }
    var newProfileName by remember { mutableStateOf("") }

    val filterTabs = remember(allProfiles) {
        listOf("All", "My Saved") + BuiltInProfiles.ALL.map { it.category }.distinct()
    }
    var selectedFilter by remember { mutableStateOf("All") }
    val visibleProfiles = remember(allProfiles, selectedFilter) {
        when (selectedFilter) {
            "All" -> allProfiles
            "My Saved" -> allProfiles.filter { !it.isBuiltIn || it.id == BuiltInProfiles.CUSTOM_DEFAULT.id }
            else -> allProfiles.filter { it.category == selectedFilter }
        }
    }
    val profileRows = remember(visibleProfiles) { visibleProfiles.chunked(2) }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = AutomotiveColors.Surface,
            title = { Text("Save Sound Profile", color = AutomotiveColors.TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newProfileName,
                    onValueChange = { newProfileName = it },
                    label = { Text("Profile Name (e.g. Morning Commute)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCustomProfile(newProfileName)
                        newProfileName = ""
                        showSaveDialog = false
                    },
                    enabled = newProfileName.isNotBlank()
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sound Profiles",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = AutomotiveColors.TextPrimary
                    )
                    Text(
                        text = "Tap any mode to apply • Active: ${activeProfile.name}",
                        fontSize = 12.sp,
                        color = AutomotiveColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = { showSaveDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.padding(horizontal = 2.dp))
                    Text("Save", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                filterTabs.forEach { tab ->
                    FilterChip(
                        selected = selectedFilter == tab,
                        onClick = { selectedFilter = tab },
                        label = { Text(tab, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AutomotiveColors.PrimaryCyan.copy(alpha = 0.18f),
                            selectedLabelColor = AutomotiveColors.PrimaryCyan
                        )
                    )
                }
            }
        }

        items(profileRows, key = { row -> row.joinToString("_") { it.id } }) { rowProfiles ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowProfiles.forEach { profile ->
                    ProfileGridTile(
                        profile = profile,
                        isSelected = profile.id == persisted.activeProfileId,
                        onSelect = { viewModel.selectProfile(profile) },
                        onDelete = if (!profile.isBuiltIn) {
                            { viewModel.deleteCustomProfile(profile.id) }
                        } else {
                            null
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowProfiles.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ProfileGridTile(
    profile: DspProfile,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) {
                AutomotiveColors.PrimaryCyan.copy(alpha = 0.10f)
            } else {
                AutomotiveColors.Surface
            }
        ),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) AutomotiveColors.PrimaryCyan else AutomotiveColors.BorderSubtle
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = profile.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) AutomotiveColors.PrimaryCyan else AutomotiveColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Active",
                        tint = AutomotiveColors.ActiveGreen,
                        modifier = Modifier.size(16.dp)
                    )
                } else if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(20.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete profile",
                            tint = AutomotiveColors.AlertRed,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            Text(
                text = profile.description,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                color = AutomotiveColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(28.dp)
            )
            StatusPill(
                text = if (isSelected) "Active" else profile.category,
                color = if (isSelected) AutomotiveColors.ActiveGreen else AutomotiveColors.TextSecondary
            )
        }
    }
}
