package com.feelgoodinc.paymentapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reliability QA: changes waiting to sync are counted and reported once synced (NFR-01, 04, 06, 07). */
class SyncTrackerTest {

    // ---------- SyncTracker on its own ----------

    @Test
    fun online_change_isPendingUntilConfirmed_butNotReportedAsSynced() {
        val tracker = SyncTracker()
        val expense = tracker.started("Expense", online = true)
        assertEquals(1, tracker.pending.size) // NFR-04: counted while in flight

        assertTrue(tracker.finished(expense, success = true).isEmpty()) // nothing waited: no "Sync succeeded"
        assertTrue(tracker.pending.isEmpty())
    }

    @Test
    fun offline_changes_areReportedOnceAllHaveSynced_inOrder() {
        val tracker = SyncTracker()
        val expense = tracker.started("Expense", online = false)
        val payment = tracker.started("Payment", online = false)
        assertEquals(2, tracker.pending.size) // NFR-04

        assertTrue(tracker.finished(expense, success = true).isEmpty()) // one still waiting
        assertEquals(listOf("Expense", "Payment"), tracker.finished(payment, success = true)) // NFR-07
        assertTrue(tracker.pending.isEmpty())
    }

    @Test
    fun connectionLost_makesInFlightChangesWaitToo() {
        val tracker = SyncTracker()
        val expense = tracker.started("Expense", online = true)

        tracker.connectionLost()

        assertTrue(tracker.pending.single().waitedForConnection)
        assertEquals(listOf("Expense"), tracker.finished(expense, success = true))
    }

    @Test
    fun refusedChange_isRemoved_andNeverReportedAsSynced() {
        val tracker = SyncTracker()
        val expense = tracker.started("Expense", online = false)

        assertTrue(tracker.finished(expense, success = false).isEmpty())
        assertTrue(tracker.pending.isEmpty())
    }

    @Test
    fun mixedResults_reportOnlyTheSyncedOnes() {
        val tracker = SyncTracker()
        val expense = tracker.started("Expense", online = false)
        val invite = tracker.started("Invite", online = false)

        tracker.finished(expense, success = true)
        assertEquals(listOf("Expense"), tracker.finished(invite, success = false))
    }

    @Test
    fun finishingTwice_isIgnored() {
        val tracker = SyncTracker()
        val expense = tracker.started("Expense", online = false)
        tracker.finished(expense, success = true)

        assertTrue(tracker.finished(expense, success = true).isEmpty())
    }

    @Test
    fun afterReporting_startsAFreshReport() {
        val tracker = SyncTracker()
        tracker.finished(tracker.started("Expense", online = false), success = true)

        assertEquals(listOf("Payment"), tracker.finished(tracker.started("Payment", online = false), success = true))
    }

    // ---------- AppViewModel feedback (no Firebase: no session, changes stay local) ----------

    private fun addLunch(vm: AppViewModel) =
        vm.addExpense("g1", "Lunch", 3000, ME, listOf(ME, "maya"), note = "", hasReceipt = false)

    @Test
    fun online_change_showsSaved() {
        val vm = AppViewModel()
        addLunch(vm)
        assertEquals("Expense saved", vm.feedback) // NFR-05
    }

    @Test
    fun offline_change_staysUsable_andSaysItWillRetry() {
        val vm = AppViewModel()
        vm.setDeviceOnline(false)
        assertFalse(vm.isOnline)

        val id = addLunch(vm)

        assertTrue(vm.expense(id) != null) // NFR-02/03: data still usable locally
        assertTrue(vm.feedback!!.contains("will retry")) // NFR-06
    }

    @Test
    fun deviceConnection_decidesIfOnline() {
        val vm = AppViewModel()
        vm.setDeviceOnline(false)
        assertFalse(vm.isOnline)
        vm.setDeviceOnline(true)
        assertTrue(vm.isOnline)
    }

    @Test
    fun goingOffline_withoutReachingTheServer_isNotASync() {
        val vm = AppViewModel()
        assertEquals("Not yet", vm.lastSynced)
        vm.setDeviceOnline(false)
        assertEquals("Not yet", vm.lastSynced)
    }
}
