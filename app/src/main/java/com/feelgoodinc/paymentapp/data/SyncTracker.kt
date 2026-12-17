package com.feelgoodinc.paymentapp.data

/**
 * A change saved on this device that the server hasn't confirmed yet.
 * [waitedForConnection] = it was made offline, or the connection dropped before it was confirmed.
 */
data class PendingRequest(val id: Int, val description: String, val waitedForConnection: Boolean)

/**
 * Reliability: keeps count of changes waiting to sync (NFR-01, 04, 06, 07).
 *
 * Firestore applies every change to its local copy at once and retries sending it by itself until
 * the server confirms it. Firestore doesn't tell the app how many writes are still waiting, so
 * AppViewModel reports each write here when it starts and when Firestore confirms or refuses it.
 *
 * [items] is passed in so AppViewModel can use a Compose state list (the offline banner redraws
 * when it changes) while unit tests can use a plain list.
 */
class SyncTracker(private val items: MutableList<PendingRequest> = mutableListOf()) {
    private var nextId = 1

    /** Changes that waited for the connection and have been confirmed since the last report. */
    private val synced = mutableListOf<String>()

    val pending: List<PendingRequest> get() = items.toList()

    /** A write was handed to Firestore. [online] = false means it has to wait for the connection (NFR-06). */
    fun started(description: String, online: Boolean): PendingRequest =
        PendingRequest(nextId++, description, waitedForConnection = !online).also { items += it }

    /** The connection dropped: everything not confirmed yet now waits for it too. */
    fun connectionLost() {
        for (i in items.indices) items[i] = items[i].copy(waitedForConnection = true)
    }

    /**
     * Firestore confirmed ([success]) or refused a write. Once nothing is waiting any more, returns
     * the changes that waited for the connection and then synced (NFR-07); otherwise an empty list.
     * Refused writes are never reported as synced.
     */
    fun finished(request: PendingRequest, success: Boolean): List<String> {
        val index = items.indexOfFirst { it.id == request.id }
        if (index < 0) return emptyList()
        val done = items.removeAt(index)
        if (success && done.waitedForConnection) synced += done.description
        if (items.isNotEmpty() || synced.isEmpty()) return emptyList()
        return synced.toList().also { synced.clear() }
    }
}
