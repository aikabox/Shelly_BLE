package com.shellyble.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shellyble.app.BuildConfig
import com.shellyble.app.R
import com.shellyble.app.ui.theme.OnStateOnGreen
import com.shellyble.app.ui.theme.StateOnGreen
import com.shellyble.app.update.AppUpdateState
import com.shellyble.app.update.GitHubReleaseUtils
import com.shellyble.app.update.UpdateCheckStatus

@Composable
fun AppUpdateCard(
    updateState: AppUpdateState,
    onSaveRepositoryUrl: (String) -> Boolean,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
) {
    var showEditDialog by remember { mutableStateOf(false) }

    val status = updateState.status
    val isUpdateAvailable = status is UpdateCheckStatus.UpdateAvailable
    val isChecking = status is UpdateCheckStatus.Checking
    val isDownloading = status is UpdateCheckStatus.Downloading

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_system_update),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.section_app_update),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.update_current_version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.label_update_repo),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = updateState.repositoryUrl,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("update_repo_url_text"),
                        )
                    }

                    IconButton(
                        onClick = { showEditDialog = true },
                        enabled = !isChecking && !isDownloading,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_repo_button"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_edit),
                            contentDescription = stringResource(R.string.cd_edit_repo),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            when (status) {
                is UpdateCheckStatus.UpToDate -> {
                    Text(
                        text = stringResource(R.string.update_up_to_date, status.latestVersion),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }

                is UpdateCheckStatus.UpdateAvailable -> {
                    val sizeSuffix = GitHubReleaseUtils.formatBytes(status.release.apkSizeBytes)
                    val detail = if (sizeSuffix.isNotEmpty()) {
                        "${status.release.apkName} • $sizeSuffix"
                    } else {
                        status.release.apkName
                    }
                    Text(
                        text = stringResource(R.string.update_available_format, status.release.version, detail),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = StateOnGreen,
                    )
                    if (updateState.permissionNotice) {
                        Text(
                            text = stringResource(R.string.update_permission_required),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }

                is UpdateCheckStatus.Downloading -> {
                    val progress = status.progressPercent
                    if (progress != null) {
                        LinearProgressIndicator(
                            progress = { progress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = StateOnGreen,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = StateOnGreen,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                }

                is UpdateCheckStatus.Error -> {
                    Text(
                        text = status.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                UpdateCheckStatus.Idle,
                UpdateCheckStatus.Checking,
                -> Unit
            }

            Button(
                onClick = {
                    if (isUpdateAvailable) {
                        onInstallUpdate()
                    } else {
                        onCheckUpdates()
                    }
                },
                enabled = !isChecking && !isDownloading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isUpdateAvailable) StateOnGreen else MaterialTheme.colorScheme.primary,
                    contentColor = if (isUpdateAvailable) OnStateOnGreen else MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag(if (isUpdateAvailable) "install_update_button" else "check_updates_button"),
            ) {
                val buttonText = when (status) {
                    UpdateCheckStatus.Checking -> stringResource(R.string.btn_checking_updates)
                    is UpdateCheckStatus.UpdateAvailable -> stringResource(R.string.btn_install_update)
                    is UpdateCheckStatus.Downloading -> {
                        val pct = status.progressPercent
                        if (pct != null) {
                            stringResource(R.string.btn_downloading_update, pct)
                        } else {
                            stringResource(R.string.btn_downloading_indeterminate)
                        }
                    }

                    else -> stringResource(R.string.btn_check_updates)
                }
                Text(
                    text = buttonText,
                    fontWeight = if (isUpdateAvailable) FontWeight.Bold else FontWeight.SemiBold,
                )
            }
        }
    }

    if (showEditDialog) {
        EditRepositoryDialog(
            initialUrl = updateState.repositoryUrl,
            onDismiss = { showEditDialog = false },
            onSave = { newUrl ->
                if (onSaveRepositoryUrl(newUrl)) {
                    showEditDialog = false
                    true
                } else {
                    false
                }
            },
        )
    }
}

@Composable
private fun EditRepositoryDialog(
    initialUrl: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Boolean,
) {
    var draftUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var invalidError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.dialog_edit_repo_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draftUrl,
                    onValueChange = {
                        draftUrl = it
                        invalidError = false
                    },
                    label = { Text(stringResource(R.string.dialog_edit_repo_label)) },
                    isError = invalidError,
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("repo_url_input"),
                )
                if (invalidError) {
                    Text(
                        text = "Inserisci un link GitHub valido (es. https://github.com/utente/repo/releases)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                TextButton(
                    onClick = {
                        draftUrl = GitHubReleaseUtils.DEFAULT_RELEASES_URL
                        invalidError = false
                    },
                    modifier = Modifier.testTag("reset_repo_button"),
                ) {
                    Text(text = stringResource(R.string.dialog_edit_repo_reset))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!onSave(draftUrl)) {
                        invalidError = true
                    }
                },
                modifier = Modifier.testTag("save_repo_button"),
            ) {
                Text(text = stringResource(R.string.dialog_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_repo_button"),
            ) {
                Text(text = stringResource(R.string.dialog_cancel))
            }
        },
    )
}
