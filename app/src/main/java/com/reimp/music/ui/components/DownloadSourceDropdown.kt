package com.reimp.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.reimp.music.data.download.MusicDownloader
import com.reimp.music.model.DownloadSource

/**
 * Expressive SplitButtonLayout combining the primary Download action
 * with the Download Source Dropdown (YouTube Music vs. Mornye api.zarz.moe).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DownloadSplitButton(
    selectedSource: DownloadSource,
    mornyeApiUrl: String,
    isOffline: Boolean,
    onDownloadClick: () -> Unit,
    onSelectSource: (DownloadSource) -> Unit,
    onMornyeApiUrlChange: (String) -> Unit,
    onResetMornyeApiUrl: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        SplitButtonLayout(
            leadingButton = {
                SplitButtonDefaults.LeadingButton(onClick = onDownloadClick) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isOffline) {
                            "Re-download (${selectedSource.label})"
                        } else {
                            "Download • ${selectedSource.label}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            },
            trailingButton = {
                SplitButtonDefaults.TrailingButton(
                    checked = expanded,
                    onCheckedChange = { expanded = it },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowDropDown,
                        contentDescription = "Choose download source",
                        modifier = Modifier.size(20.dp),
                    )
                }
            },
        )

        DownloadSourceMenu(
            expanded = expanded,
            selected = selectedSource,
            mornyeApiUrl = mornyeApiUrl,
            onDismiss = { expanded = false },
            onSelect = {
                onSelectSource(it)
                if (it == DownloadSource.YOUTUBE_MUSIC) expanded = false
            },
            onMornyeApiUrlChange = onMornyeApiUrlChange,
            onResetMornyeApiUrl = onResetMornyeApiUrl,
        )
    }
}

/**
 * Compact pill dropdown for the top app bar.
 */
@Composable
fun DownloadSourceDropdown(
    selected: DownloadSource,
    mornyeApiUrl: String,
    onSelect: (DownloadSource) -> Unit,
    onMornyeApiUrlChange: (String) -> Unit,
    onResetMornyeApiUrl: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable { expanded = true },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                Icon(
                    imageVector = if (selected == DownloadSource.MORNYE) {
                        Icons.Rounded.HighQuality
                    } else {
                        Icons.Rounded.MusicNote
                    },
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (selected == DownloadSource.MORNYE) "DL: Mornye" else "DL: YTM",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = "Choose download source",
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        DownloadSourceMenu(
            expanded = expanded,
            selected = selected,
            mornyeApiUrl = mornyeApiUrl,
            onDismiss = { expanded = false },
            onSelect = {
                onSelect(it)
                if (it == DownloadSource.YOUTUBE_MUSIC) expanded = false
            },
            onMornyeApiUrlChange = onMornyeApiUrlChange,
            onResetMornyeApiUrl = onResetMornyeApiUrl,
        )
    }
}

@Composable
private fun DownloadSourceMenu(
    expanded: Boolean,
    selected: DownloadSource,
    mornyeApiUrl: String,
    onDismiss: () -> Unit,
    onSelect: (DownloadSource) -> Unit,
    onMornyeApiUrlChange: (String) -> Unit,
    onResetMornyeApiUrl: () -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .width(305.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text(
                text = "Download Source",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Streaming is always YouTube Music",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

        DownloadSource.entries.forEach { source ->
            DropdownMenuItem(
                text = {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = source.label,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = source.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = source.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                leadingIcon = {
                    Icon(
                        imageVector = if (source == DownloadSource.MORNYE) {
                            Icons.Rounded.HighQuality
                        } else {
                            Icons.Rounded.MusicNote
                        },
                        contentDescription = null,
                    )
                },
                trailingIcon = {
                    if (selected == source) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
                onClick = { onSelect(source) },
            )
        }

        if (selected == DownloadSource.MORNYE) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Mornye API Endpoint (Auto)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (mornyeApiUrl != MusicDownloader.DEFAULT_MORNYE_API_URL) {
                        IconButton(
                            onClick = onResetMornyeApiUrl,
                            modifier = Modifier.size(24.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Reset to api.zarz.moe",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = mornyeApiUrl,
                    onValueChange = onMornyeApiUrlChange,
                    placeholder = { Text(MusicDownloader.DEFAULT_MORNYE_API_URL) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
