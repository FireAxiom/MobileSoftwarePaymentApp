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

    private val expense = Expense(
        id = "e1", groupId = "g1", description = "Groceries", amount = 9000, paidById = "uidA",
        splitBetween = listOf("uidA", "uidB"), note = "Food", receiptUri = "file:///images/receipt.jpg", date = "Oct 16, 2026", createdAt = 1_700_000_000_000,
    )
    private val payment = Payment("p1", "g1", fromId = "uidB", toId = "uidA", amount = 4500, date = "Oct 30, 2026", createdAt = 1_700_000_100_000)

    @Test
    fun expense_roundTrip_keepsAllFields_andIdsComeFromPath() {
        assertEquals(expense, expenseFromFirestore("e1", "g1", expense.toFirestore()))
        assertEquals(false, expense.toFirestore().containsKey("groupId"))
    }

    @Test
    fun expense_amountStoredAsOtherNumberType_isReadAsCents() {
        // Firestore gives whole numbers back as Long, but be safe with Int/Double too.
        val data = expense.toFirestore() + ("amount" to 9000.0)
        assertEquals(9000L, expenseFromFirestore("e1", "g1", data)?.amount)
    }

    @Test
    fun expense_missingRequiredField_isSkipped() {
        listOf("description", "amount", "paidById", "splitBetween").forEach { key ->
            assertNull("without $key", expenseFromFirestore("e1", "g1", expense.toFirestore() - key))
        }
    }

    @Test
    fun expense_optionalFields_haveDefaults() {
        val data = mapOf("description" to "Fuel", "amount" to 100L, "paidById" to "uidA", "splitBetween" to listOf("uidA"))
        val read = expenseFromFirestore("e2", "g1", data)!!
        assertEquals("", read.note)
        assertEquals(false, read.hasReceipt)
        assertEquals(0L, read.createdAt)
    }

    @Test
    fun payment_roundTrip_keepsAllFields() {
        assertEquals(payment, paymentFromFirestore("p1", "g1", payment.toFirestore()))
    }

    @Test
    fun payment_missingRequiredField_isSkipped() {
        listOf("fromId", "toId", "amount").forEach { key ->
            assertNull("without $key", paymentFromFirestore("p1", "g1", payment.toFirestore() - key))
        }
    }
}
