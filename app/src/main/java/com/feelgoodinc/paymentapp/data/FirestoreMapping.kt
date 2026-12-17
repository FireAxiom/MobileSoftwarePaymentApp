package com.feelgoodinc.paymentapp.data

/*
 * Converts between the app's models and the maps stored in Firestore.
 * Kept free of Firebase classes so the conversions can be unit tested.
 */

/** Shown for a member whose profile (users/{uid}) is missing or not loaded yet. */
const val UNKNOWN_USER = "Unknown member"

/** groups/{groupId}. The id is the document id, so it isn't stored as a field. */
/** groups/{groupId}. The id is the document id, so it isn't stored as a field. */
fun Group.toFirestore(): Map<String, Any> = buildMap {
    put("name", name)
    put("description", description)
    put("adminId", adminId)
    put("memberIds", memberIds)
    imageUri?.let { put("imageUri", it) } // only stored when the group has an image
}

/** Returns null for a document that lacks a required field, so one bad document can't crash the list. */
fun groupFromFirestore(id: String, data: Map<String, Any?>?): Group? {
    if (data == null) return null
    val name = data["name"] as? String ?: return null
    val adminId = data["adminId"] as? String ?: return null
    val memberIds = (data["memberIds"] as? List<*>)?.filterIsInstance<String>() ?: return null
    return Group(
        id = id,
        name = name,
        description = data["description"] as? String ?: "",
        memberIds = memberIds,
        adminId = adminId,
        imageUri = data["imageUri"] as? String,
    )
}

/** invites/{groupId}_{email}. The id is the document id, so it isn't stored as a field. */
fun Invite.toFirestore(): Map<String, Any> = mapOf(
    "groupId" to groupId,
    "groupName" to groupName,
    "description" to description,
    "fromUserId" to fromUserId,
    "email" to email,
    "memberIds" to memberIds,
)

/** Returns null for a document that lacks a required field. */
fun inviteFromFirestore(id: String, data: Map<String, Any?>?): Invite? {
    if (data == null) return null
    return Invite(
        id = id,
        groupId = data["groupId"] as? String ?: return null,
        groupName = data["groupName"] as? String ?: return null,
        description = data["description"] as? String ?: "",
        fromUserId = data["fromUserId"] as? String ?: return null,
        email = data["email"] as? String ?: return null,
        memberIds = (data["memberIds"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
    )
}

/** groups/{groupId}/expenses/{expenseId}. The ids come from the path, so they aren't stored. */
fun Expense.toFirestore(): Map<String, Any> = buildMap {
    put("description", description)
    put("amount", amount)
    put("paidById", paidById)
    put("splitBetween", splitBetween)
    put("note", note)
    receiptUri?.let { put("receiptUri", it) } // only stored when a receipt is attached
    put("date", date)
    put("createdAt", createdAt)
}

/** Returns null for a document that lacks a required field. */
fun expenseFromFirestore(id: String, groupId: String, data: Map<String, Any?>?): Expense? {
    if (data == null) return null
    return Expense(
        id = id,
        groupId = groupId,
        description = data["description"] as? String ?: return null,
        amount = (data["amount"] as? Number)?.toLong() ?: return null,
        paidById = data["paidById"] as? String ?: return null,
        splitBetween = (data["splitBetween"] as? List<*>)?.filterIsInstance<String>() ?: return null,
        note = data["note"] as? String ?: "",
        receiptUri = data["receiptUri"] as? String,
        date = data["date"] as? String ?: "",
        createdAt = (data["createdAt"] as? Number)?.toLong() ?: 0L,
    )
}

/** groups/{groupId}/payments/{paymentId}. The ids come from the path, so they aren't stored. */
fun Payment.toFirestore(): Map<String, Any> = mapOf(
    "fromId" to fromId,
    "toId" to toId,
    "amount" to amount,
    "date" to date,
    "createdAt" to createdAt,
)

/** Returns null for a document that lacks a required field. */
fun paymentFromFirestore(id: String, groupId: String, data: Map<String, Any?>?): Payment? {
    if (data == null) return null
    return Payment(
        id = id,
        groupId = groupId,
        fromId = data["fromId"] as? String ?: return null,
        toId = data["toId"] as? String ?: return null,
        amount = (data["amount"] as? Number)?.toLong() ?: return null,
        date = data["date"] as? String ?: "",
        createdAt = (data["createdAt"] as? Number)?.toLong() ?: 0L,
    )
}

/** users/{uid}/notifications/{id}. Empty optional fields aren't stored. */
fun AppNotification.toFirestore(): Map<String, Any> = buildMap {
    put("type", type.name)
    put("title", title)
    put("body", body)
    put("createdAt", createdAt)
    groupId?.let { put("groupId", it) }
    expenseId?.let { put("expenseId", it) }
    fromUserId?.let { put("fromUserId", it) }
}

/** Returns null for a document that lacks a required field or has an unknown type (e.g. from a newer app). */
fun notificationFromFirestore(id: String, data: Map<String, Any?>?): AppNotification? {
    if (data == null) return null
    val type = NotificationType.entries.find { it.name == data["type"] } ?: return null
    return AppNotification(
        id = id,
        type = type,
        title = data["title"] as? String ?: return null,
        body = data["body"] as? String ?: "",
        createdAt = (data["createdAt"] as? Number)?.toLong() ?: 0L,
        groupId = data["groupId"] as? String,
        expenseId = data["expenseId"] as? String,
        fromUserId = data["fromUserId"] as? String,
    )
}

/** users/{uid}. A missing document still gives a usable [User]. */
fun userFromFirestore(id: String, data: Map<String, Any?>?): User = User(
    id = id,
    name = (data?.get("name") as? String)?.takeIf { it.isNotBlank() } ?: UNKNOWN_USER,
    email = data?.get("email") as? String ?: "",
)
