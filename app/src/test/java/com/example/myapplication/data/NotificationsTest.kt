package com.feelgoodinc.paymentapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class NotificationsTest {

    private fun notification(type: NotificationType, groupId: String? = "g1", expenseId: String? = null) =
        AppNotification("n1", type, "Title", "Body", createdAt = 0L, groupId = groupId, expenseId = expenseId, fromUserId = "uidA")

    // ---------- Settings (27) ----------

    @Test
    fun defaultSettings_showEverything() {
        NotificationType.entries.forEach { assertTrue(it.name, isShown(it, Settings())) }
    }

    @Test
    fun eachSetting_hidesOnlyItsOwnCategory() {
        val noExpenses = Settings(notifyExpenses = false)
        assertFalse(isShown(NotificationType.EXPENSE, noExpenses))
        assertTrue(isShown(NotificationType.PAYMENT, noExpenses))

        val noPayments = Settings(notifyPayments = false)
        assertFalse(isShown(NotificationType.PAYMENT, noPayments))
        assertFalse(isShown(NotificationType.REMINDER, noPayments))
        assertTrue(isShown(NotificationType.EXPENSE, noPayments))

        val noInvites = Settings(notifyInvites = false)
        assertFalse(isShown(NotificationType.MEMBER, noInvites))
    }

    @Test
    fun groupChangesAndSync_alwaysShow() {
        val nothing = Settings(notifyInvites = false, notifyExpenses = false, notifyPayments = false)
        assertTrue(isShown(NotificationType.GROUP, nothing))
        assertTrue(isShown(NotificationType.SYNC, nothing))
    }

    // ---------- Where a tap goes ----------

    @Test
    fun targets_matchTheNavigationModel() {
        assertEquals(NotificationTarget.Expense("e1"), targetOf(notification(NotificationType.EXPENSE, expenseId = "e1")))
        assertEquals(NotificationTarget.Group("g1"), targetOf(notification(NotificationType.PAYMENT)))
        assertEquals(NotificationTarget.Group("g1"), targetOf(notification(NotificationType.MEMBER)))
        assertEquals(NotificationTarget.Balances("g1"), targetOf(notification(NotificationType.REMINDER)))
        assertNull(targetOf(notification(NotificationType.GROUP)))
        assertNull(targetOf(notification(NotificationType.SYNC, groupId = null)))
    }

    @Test
    fun expenseWithoutId_fallsBackToGroup() {
        assertEquals(NotificationTarget.Group("g1"), targetOf(notification(NotificationType.EXPENSE)))
    }

    // ---------- Time labels ----------

    @Test
    fun timeAgo_labels() {
        val now = 10 * 24 * 3_600_000L
        val minute = 60_000L
        val hour = 60 * minute
        assertEquals("Just now", timeAgo(now - 30_000, now))
        assertEquals("Just now", timeAgo(now + 5_000, now)) // clock slightly ahead on the sender's phone
        assertEquals("5 min ago", timeAgo(now - 5 * minute, now))
        assertEquals("1 hour ago", timeAgo(now - 90 * minute, now))
        assertEquals("3 hours ago", timeAgo(now - 3 * hour, now))
        assertEquals("Yesterday", timeAgo(now - 30 * hour, now))
    }

    @Test
    fun timeAgo_olderThanTwoDays_showsDate() {
        val created = Calendar.getInstance().apply { set(2026, Calendar.OCTOBER, 16, 12, 0) }.timeInMillis
        assertEquals("Oct 16, 2026", timeAgo(created, created + 3 * 24 * 3_600_000L))
    }

    // ---------- Firestore ----------

    @Test
    fun notification_roundTrip_keepsAllFields() {
        val n = AppNotification("n1", NotificationType.EXPENSE, "Maya added Fuel", "Cabin · $90.00", 123L, "g1", "e1", "uidA")
        assertEquals(n, notificationFromFirestore("n1", n.toFirestore()))
    }

    @Test
    fun notification_emptyOptionalFields_areNotStored() {
        val n = AppNotification("n1", NotificationType.GROUP, "Removed", "", 123L)
        assertEquals(setOf("type", "title", "body", "createdAt"), n.toFirestore().keys)
    }

    @Test
    fun notification_unknownTypeOrMissingTitle_isSkipped() {
        assertNull(notificationFromFirestore("n1", mapOf("type" to "SOMETHING_NEW", "title" to "Hi")))
        assertNull(notificationFromFirestore("n1", mapOf("type" to "EXPENSE")))
        assertNull(notificationFromFirestore("n1", null))
    }
}
