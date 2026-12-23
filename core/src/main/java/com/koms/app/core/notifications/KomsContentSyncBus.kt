package com.koms.app.core.notifications

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

data class ContentSyncEvent(
    val contentType: String = "ALL",
    val action: String = "UPDATED",
    val pageKey: String? = null,
    val entityId: String? = null,
    val emittedAtEpochMs: Long = System.currentTimeMillis(),
)

/**
 * In-process broadcast bus connecting FCM content update messages and manual cache invalidations
 * to active public/student screens without requiring an app restart.
 */
@Singleton
class KomsContentSyncBus @Inject constructor() {
    private val _events = MutableSharedFlow<ContentSyncEvent>(extraBufferCapacity = 24)
    val events: SharedFlow<ContentSyncEvent> = _events.asSharedFlow()

    fun emit(event: ContentSyncEvent) {
        _events.tryEmit(event)
    }
}
