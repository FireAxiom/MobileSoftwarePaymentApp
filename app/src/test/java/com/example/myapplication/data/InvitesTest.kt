package com.feelgoodinc.paymentapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InvitesTest {

    private fun error(email: String, members: List<String> = emptyList(), pending: List<String> = emptyList()) =
        inviteEmailError(email, myEmail = "alex@email.com", memberEmails = members, pendingEmails = pending)

    @Test
    fun normalizeEmail_trimsAndLowercases() {
        assertEquals("maya@email.com", normalizeEmail("  Maya@Email.COM "))
    }

    @Test
    fun inviteId_isSameForDifferentlyTypedEmail() {
        assertEquals("g1_maya@email.com", inviteId("g1", "Maya@Email.com "))
        assertEquals(inviteId("g1", "maya@email.com"), inviteId("g1", " MAYA@email.com"))
    }

    @Test
    fun isValidEmail_acceptsSpacesAround_butNotBlankOrIncomplete() {
        assertTrue(isValidEmail(" Maya@Email.com "))
        assertFalse(isValidEmail(""))
        assertFalse(isValidEmail("maya@email"))
    }

    @Test
    fun validNewEmail_hasNoError() {
        assertNull(error("maya@email.com"))
    }

    @Test
    fun invalidEmail_isRejected() {
        listOf("", "maya", "maya@", "@email.com", "maya@email", "ma ya@email.com", "maya/x@email.com").forEach {
            assertEquals("for '$it'", "Enter a valid email address.", error(it))
        }
    }

    @Test
    fun ownEmail_isRejected_ignoringCase() {
        assertEquals("That's your own email.", error(" ALEX@email.com"))
    }

    @Test
    fun existingMember_isRejected() {
        assertEquals("Already a member of this group.", error("maya@email.com", members = listOf("Maya@Email.com")))
    }

    @Test
    fun alreadyInvited_pointsToResend() {
        assertEquals("Already invited. Use Resend below.", error("sam@email.com", pending = listOf("sam@email.com")))
    }

    @Test
    fun invite_roundTrip_keepsAllFields() {
        val invite = Invite("g1_sam@email.com", "g1", "Cabin", "Lake trip", "uidA", "sam@email.com", listOf("uidA", "uidB"))
        assertEquals(invite, inviteFromFirestore(invite.id, invite.toFirestore()))
        assertEquals(
            setOf("groupId", "groupName", "description", "fromUserId", "email", "memberIds"),
            invite.toFirestore().keys,
        )
    }

    @Test
    fun invite_missingRequiredField_isSkipped() {
        assertNull(inviteFromFirestore("x", mapOf("groupId" to "g1", "groupName" to "Cabin", "fromUserId" to "uidA")))
        assertNull(inviteFromFirestore("x", null))
    }
}
