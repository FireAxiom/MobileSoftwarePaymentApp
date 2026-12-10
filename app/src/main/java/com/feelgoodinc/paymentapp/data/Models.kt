package com.feelgoodinc.paymentapp.data

/** The id of the logged-in user. Everything is shown from "my" point of view. */
const val ME = "me"

data class User(val id: String, val name: String, val email: String)

data class Group(
    val id: String,
    val name: String,
    val description: String,
    val memberIds: List<String>,
    val adminId: String,
)

data class Expense(
    val id: String,
    val groupId: String,
    val description: String,
    val amount: Long, // cents: $90.00 = 9000
    val paidById: String,
    val splitBetween: List<String>, // split equally between these people
    val note: String = "",
    val hasReceipt: Boolean = false,
    val date: String, // shown as is: "Oct 16, 2026"
    val createdAt: Long = 0L, // epoch millis, for ordering
)

/** A payment that was made outside the app and is only recorded here. */
data class Payment(
    val id: String,
    val groupId: String,
    val fromId: String,
    val toId: String,
    val amount: Long, // cents
    val date: String,
    val createdAt: Long = 0L, // epoch millis, for ordering
)

/** "fromId owes toId this amount" (cents) – calculated by DebtCalculation, never stored. */
data class Debt(val fromId: String, val toId: String, val amount: Long)

/**
 * An invitation to join a group, stored at invites/{groupId}_{email} (see [inviteId]).
 * The same document is "received" for the invited email (04, 10) and "pending" for the group (12, 25).
 * [groupName], [description] and [memberIds] are copied when it is sent, because the invited
 * person can't read the group until they have joined.
 */
data class Invite(
    val id: String,
    val groupId: String,
    val groupName: String,
    val description: String,
    val fromUserId: String,
    val email: String, // normalized, see normalizeEmail
    val memberIds: List<String>,
)

enum class NotificationType { ACTIVITY, SYNC }

data class AppNotification(
    val id: String,
    val type: NotificationType,
    val title: String,
    val body: String,
    val time: String,
    val groupId: String? = null,
    val expenseId: String? = null,
)

data class Settings(
    val currency: String = "USD",
    val language: String = "English",
    val dateFormat: String = "DD/MM/YYYY",
    val pushNotifications: Boolean = true,
    val emailNotifications: Boolean = false,
    val notifyInvites: Boolean = true,
    val notifyExpenses: Boolean = true,
    val notifyPayments: Boolean = true,
)
