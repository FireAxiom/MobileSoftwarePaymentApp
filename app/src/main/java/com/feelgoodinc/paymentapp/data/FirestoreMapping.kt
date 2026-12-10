package com.feelgoodinc.paymentapp.data

/*
 * Converts between the app's models and the maps stored in Firestore.
 * Kept free of Firebase classes so the conversions can be unit tested.
 */

/** Shown for a member whose profile (users/{uid}) is missing or not loaded yet. */
const val UNKNOWN_USER = "Unknown member"

/** groups/{groupId}. The id is the document id, so it isn't stored as a field. */
fun Group.toFirestore(): Map<String, Any> = mapOf(
    "name" to name,
    "description" to description,
    "adminId" to adminId,
    "memberIds" to memberIds,
)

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
    )
}

/** users/{uid}. A missing document still gives a usable [User]. */
fun userFromFirestore(id: String, data: Map<String, Any?>?): User = User(
    id = id,
    name = (data?.get("name") as? String)?.takeIf { it.isNotBlank() } ?: UNKNOWN_USER,
    email = data?.get("email") as? String ?: "",
)
