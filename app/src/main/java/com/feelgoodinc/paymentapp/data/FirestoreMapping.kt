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

/** users/{uid}. A missing document still gives a usable [User]. */
fun userFromFirestore(id: String, data: Map<String, Any?>?): User = User(
    id = id,
    name = (data?.get("name") as? String)?.takeIf { it.isNotBlank() } ?: UNKNOWN_USER,
    email = data?.get("email") as? String ?: "",
)
