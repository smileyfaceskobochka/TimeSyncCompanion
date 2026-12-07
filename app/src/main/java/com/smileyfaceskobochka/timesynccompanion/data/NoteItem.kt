package com.smileyfaceskobochka.timesynccompanion.data

import kotlinx.serialization.Serializable

/**
 * Local note (reminder) created and stored entirely on the device.
 * Never synced to the TimeSyncBot server — the server acts purely as a schedule data provider.
 */
@Serializable
data class NoteItem(
    val id: Long = 0,
    /** Short title shown in the list and as the notification title. */
    val title: String = "",
    /** Body text shown under the title / in the notification content. */
    val text: String,
    /** ISO-8601 local timestamp of the reminder, e.g. "2026-10-26T14:30". */
    val noteTime: String,
    /** ISO-8601 local timestamp of creation. */
    val createdAt: String = "",
    val isDone: Boolean = false
)
