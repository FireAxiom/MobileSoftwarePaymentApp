package com.feelgoodinc.paymentapp.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * Rules for the notification feed (04). Pure functions, unit tested in NotificationsTest.
 */

/** Notification settings (27) hide whole categories; group changes and sync results always show. */
fun isShown(type: NotificationType, settings: Settings): Boolean = when (type) {
    NotificationType.EXPENSE -> settings.notifyExpenses
    NotificationType.PAYMENT, NotificationType.REMINDER -> settings.notifyPayments
    NotificationType.MEMBER -> settings.notifyInvites
    NotificationType.GROUP, NotificationType.SYNC -> true
}

/** Where tapping a notification goes. */
sealed interface NotificationTarget {
    data class Expense(val expenseId: String) : NotificationTarget // 18
    data class Group(val groupId: String) : NotificationTarget // 07
    data class Balances(val groupId: String) : NotificationTarget // 20
}

/** Null when there is nowhere to go, e.g. the group was deleted. */
fun targetOf(n: AppNotification): NotificationTarget? = when (n.type) {
    NotificationType.EXPENSE -> n.expenseId?.let { NotificationTarget.Expense(it) } ?: n.groupId?.let { NotificationTarget.Group(it) }
    NotificationType.PAYMENT, NotificationType.MEMBER -> n.groupId?.let { NotificationTarget.Group(it) }
    NotificationType.REMINDER -> n.groupId?.let { NotificationTarget.Balances(it) }
    NotificationType.GROUP, NotificationType.SYNC -> null
}

private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE
private const val DAY = 24 * HOUR

/** "Just now", "5 min ago", "3 hours ago", "Yesterday", then the date ("Oct 16, 2026"). */
fun timeAgo(createdAt: Long, now: Long = System.currentTimeMillis()): String {
    val elapsed = (now - createdAt).coerceAtLeast(0)
    return when {
        elapsed < MINUTE -> "Just now"
        elapsed < HOUR -> "${elapsed / MINUTE} min ago"
        elapsed < 2 * HOUR -> "1 hour ago"
        elapsed < DAY -> "${elapsed / HOUR} hours ago"
        elapsed < 2 * DAY -> "Yesterday"
        else -> SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(createdAt))
    }
}
