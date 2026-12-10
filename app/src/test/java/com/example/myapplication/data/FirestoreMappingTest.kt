package com.feelgoodinc.paymentapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FirestoreMappingTest {

    private val group = Group("g1", "Cabin weekend", "Lake trip", listOf("uidA", "uidB"), adminId = "uidA")

    @Test
    fun group_roundTrip_keepsAllFields() {
        assertEquals(group, groupFromFirestore("g1", group.toFirestore()))
    }

    @Test
    fun group_idIsNotStoredAsField() {
        assertEquals(setOf("name", "description", "adminId", "memberIds"), group.toFirestore().keys)
    }

    @Test
    fun group_missingDescription_defaultsToEmpty() {
        val data = mapOf("name" to "Dinner", "adminId" to "uidA", "memberIds" to listOf("uidA"))
        assertEquals("", groupFromFirestore("g2", data)?.description)
    }

    @Test
    fun group_missingRequiredField_isSkipped() {
        assertNull(groupFromFirestore("g3", mapOf("name" to "No admin", "memberIds" to listOf("uidA"))))
        assertNull(groupFromFirestore("g4", mapOf("adminId" to "uidA", "memberIds" to listOf("uidA"))))
        assertNull(groupFromFirestore("g5", mapOf("name" to "No members", "adminId" to "uidA")))
        assertNull(groupFromFirestore("g6", null))
    }

    @Test
    fun group_nonStringMemberIds_areDropped() {
        val data = mapOf("name" to "Mixed", "adminId" to "uidA", "memberIds" to listOf("uidA", 42, null))
        assertEquals(listOf("uidA"), groupFromFirestore("g7", data)?.memberIds)
    }

    @Test
    fun user_withProfile_usesStoredNameAndEmail() {
        val user = userFromFirestore("uidB", mapOf("name" to "Maya Chen", "email" to "maya@email.com"))
        assertEquals(User("uidB", "Maya Chen", "maya@email.com"), user)
    }

    @Test
    fun user_missingOrBlankProfile_fallsBackToUnknown() {
        assertEquals(User("uidC", UNKNOWN_USER, ""), userFromFirestore("uidC", null))
        assertEquals(UNKNOWN_USER, userFromFirestore("uidD", mapOf("name" to "  ")).name)
    }
}
