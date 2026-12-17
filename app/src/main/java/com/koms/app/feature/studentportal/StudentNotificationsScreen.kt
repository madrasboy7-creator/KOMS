package com.koms.app.feature.studentportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.koms.app.core.common.AsyncResource
import com.koms.app.domain.model.StudentNotification
import com.koms.app.ui.components.KomsCachedDataBanner
import com.koms.app.ui.components.KomsDateFormatter
import com.koms.app.ui.components.KomsEmptyState
import com.koms.app.ui.components.KomsErrorState
import com.koms.app.ui.components.KomsLoadingState
import com.koms.app.ui.components.KomsTopBar
import com.koms.app.ui.components.NotificationItem

@Composable
fun StudentNotificationsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToReference: (referenceType: String?, referenceId: String?) -> Unit,
    viewModel: StudentNotificationsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            KomsTopBar(
                title = "Notifications",
                subtitle = "In-app member alerts",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(
                        onClick = { viewModel.onEvent(StudentNotificationsEvent.MarkAllRead) },
                        enabled = !state.isMarkingAllRead,
                    ) {
                        Icon(imageVector = Icons.Default.DoneAll, contentDescription = "Mark all read")
                    }
                    IconButton(onClick = { viewModel.onEvent(StudentNotificationsEvent.Refresh) }) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = "Refresh notifications")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !state.unreadOnly,
                    onClick = { viewModel.onEvent(StudentNotificationsEvent.ToggleUnreadOnly(false)) },
                    label = { Text("All") },
                )
                FilterChip(
                    selected = state.unreadOnly,
                    onClick = { viewModel.onEvent(StudentNotificationsEvent.ToggleUnreadOnly(true)) },
                    label = { Text("Unread") },
                )
            }

            when (val resource = state.resource) {
                AsyncResource.Idle, AsyncResource.Loading -> {
                    KomsLoadingState(message = "Loading notifications...")
                }
                is AsyncResource.Error -> {
                    KomsErrorState(
                        message = resource.message,
                        onRetry = { viewModel.onEvent(StudentNotificationsEvent.Refresh) },
                    )
                }
                is AsyncResource.Success -> {
                    val payload = resource.data
                    val data = payload.data
                    if (data.notifications.items.isEmpty()) {
                        KomsEmptyState(
                            title = if (state.unreadOnly) "No unread notifications" else "No notifications yet",
                            message = "Updates about announcements, grading, certificates, and fee records will appear here.",
                            icon = Icons.Default.Notifications,
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (payload.isFromCache) {
                                item {
                                    KomsCachedDataBanner(
                                        lastSyncedEpochMs = payload.lastSyncedEpochMs,
                                        onRefresh = { viewModel.onEvent(StudentNotificationsEvent.Refresh) },
                                    )
                                }
                            }
                            items(data.notifications.items, key = { it.id }) { item ->
                                NotificationItem(
                                    notification = item,
                                    onClick = {
                                        viewModel.onEvent(StudentNotificationsEvent.OpenNotification(item))
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    state.selectedNotification?.let { notification ->
        NotificationDetailDialog(
            notification = notification,
            onDismiss = { viewModel.onEvent(StudentNotificationsEvent.CloseNotification) },
            onOpenTarget = {
                viewModel.onEvent(StudentNotificationsEvent.CloseNotification)
                onNavigateToReference(notification.referenceType, notification.referenceId)
            },
        )
    }
}

@Composable
private fun NotificationDetailDialog(
    notification: StudentNotification,
    onDismiss: () -> Unit,
    onOpenTarget: () -> Unit,
) {
    val hasTarget = !notification.referenceType.isNullOrBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(notification.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "${notification.notificationType} • ${KomsDateFormatter.formatIsoTimestamp(notification.createdAtIso)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(text = notification.body, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            if (hasTarget) {
                TextButton(onClick = onOpenTarget) {
                    Text("Open Section")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        },
        dismissButton = if (hasTarget) {
            {
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        } else {
            null
        },
    )
}
