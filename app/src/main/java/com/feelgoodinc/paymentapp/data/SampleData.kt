package com.feelgoodinc.paymentapp.data

import com.feelgoodinc.paymentapp.data.NotificationType.EXPENSE
import com.feelgoodinc.paymentapp.data.NotificationType.REMINDER

/** Fake starting data, taken from the examples in the lo-fi wireframes. */
object SampleData {
    val me = User(ME, "Alex Morgan", "alex.morgan@email.com")

    val users = listOf(
        me,
        User("maya", "Maya Chen", "maya.chen@email.com"),
        User("leo", "Leo Park", "leo.park@email.com"),
        User("sam", "Sam Rivera", "sam.rivera@email.com"),
    )

    val groups = listOf(
        Group("g1", "Cabin weekend", "October trip to the lake", listOf(ME, "maya", "leo"), adminId = ME),
        Group("g2", "Friday dinner", "Our monthly catch-up", listOf(ME, "maya", "leo"), adminId = "maya"),
    )

    private val everyone = listOf(ME, "maya", "leo")

    val expenses = listOf(
        Expense("e1", "g1", "Groceries", 9000, "maya", everyone, note = "Food for the weekend", hasReceipt = true, date = "Oct 16, 2026"),
        Expense("e2", "g1", "Cabin booking", 18000, "maya", everyone, date = "Oct 15, 2026"),
        Expense("e3", "g1", "Fuel", 9000, "leo", everyone, date = "Oct 17, 2026"),
        Expense("e4", "g2", "Dinner", 9600, ME, everyone, date = "Oct 18, 2026"),
    )

    val invites = listOf(
        Invite(
            id = "g3_alex.morgan@email.com",
            groupId = "g3",
            groupName = "Sunday hike",
            description = "Join Maya and Sam to split the day's expenses.",
            fromUserId = "maya",
            email = "alex.morgan@email.com",
            memberIds = listOf("maya", "sam"),
        ),
    )

    val sentInvites = listOf(
        Invite("g1_sam.rivera@email.com", "g1", "Cabin weekend", "October trip to the lake", ME, "sam.rivera@email.com", listOf(ME, "maya", "leo")),
    )

    private const val HOUR = 60 * 60 * 1000L
    private val now = System.currentTimeMillis()

    val notifications = listOf(
        AppNotification("n2", EXPENSE, "Maya added Cabin booking", "Cabin weekend · $180.00", now - 3 * HOUR, groupId = "g1", expenseId = "e2"),
        AppNotification("n3", EXPENSE, "Leo added Fuel", "Cabin weekend · $90.00", now - 26 * HOUR, groupId = "g1", expenseId = "e3"),
        AppNotification("n5", REMINDER, "Maya reminds you that you owe $70.00", "Cabin weekend", now - 50 * HOUR, groupId = "g1"),
    )

    val payments = listOf(
        Payment("p1", groupId = "g1", fromId = "maya", toId = "leo", amount = 10000, date = "Oct 30, 2026")
    )
}
