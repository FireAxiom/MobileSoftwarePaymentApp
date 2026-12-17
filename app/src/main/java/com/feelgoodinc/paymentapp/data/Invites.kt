package com.feelgoodinc.paymentapp.data

/*
 * Rules for email invitations (12). Pure functions, unit tested in InvitesTest.
 */

private val EMAIL = Regex("^[^\\s@/]+@[^\\s@/]+\\.[^\\s@/]+$")

/** True if [email] looks like an email address. */
fun isValidEmail(email: String): Boolean = EMAIL.matches(normalizeEmail(email))

/** Invites are matched on email, so "Maya@Email.com " and "maya@email.com" must be the same. */
fun normalizeEmail(email: String): String = email.trim().lowercase()

/** One invite per group and email: sending again overwrites it instead of creating a duplicate. */
fun inviteId(groupId: String, email: String): String = "${groupId}_${normalizeEmail(email)}"

/**
 * Why [email] can't be invited to the group, or null if it can.
 * [memberEmails] are the emails of the current members (including mine),
 * [pendingEmails] those already invited.
 */
fun inviteEmailError(
    email: String,
    myEmail: String,
    memberEmails: List<String>,
    pendingEmails: List<String>,
): String? {
    val normalized = normalizeEmail(email)
    return when {
        !isValidEmail(email) -> "Enter a valid email address."
        normalized == normalizeEmail(myEmail) -> "That's your own email."
        memberEmails.any { normalizeEmail(it) == normalized } -> "Already a member of this group."
        pendingEmails.any { normalizeEmail(it) == normalized } -> "Already invited. Use Resend below."
        else -> null
    }
}
