package com.feelgoodinc.paymentapp.data

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.core.content.edit
import androidx.lifecycle.ViewModel
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.WriteBatch
import kotlin.math.abs
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

/**
 * The app's single source of data. Screens read the lists below and call the functions to
 * change them; because they are Compose "state", screens redraw automatically.
 *
 * Real backend: Firebase Auth, and in Firestore users/{uid}, groups/{groupId} (with its expenses
 * and payments subcollections) and invites/{groupId}_{email}.
 * users/{uid}/notifications holds each person's feed; the person who acts writes it (no server code).
 * Not in Firestore: settings (saved on this device) and "Sync succeeded" notifications (in memory). *
 * Without a logged-in user (previews, unit tests) changes stay local and Firestore isn't touched.
 */
class AppViewModel : ViewModel() {

    companion object {
        private const val MAX_NOTIFICATIONS = 50L
        private const val LAST_SYNCED = "lastSynced"

        /** A view model filled with the wireframe examples, for Compose @Preview only (no Firebase). */
        fun preview(): AppViewModel = AppViewModel().apply {
            currentUser = SampleData.me
            SampleData.users.forEach { users[it.id] = it }
            groups.addAll(SampleData.groups)
            expenses.addAll(SampleData.expenses)
            payments.addAll(SampleData.payments)
            storedNotifications.addAll(SampleData.notifications)
            refreshNotifications()
            invites.addAll(SampleData.invites)
            sentInvites.addAll(SampleData.sentInvites)
            pendingInvites.addAll(SampleData.sentInvites)
        }
    }

    // ---------- State ----------
    var currentUser by mutableStateOf(User(ME, "", ""))
        private set

    /** Profiles of the people in my groups, loaded from users/{uid}. */
    private val users = mutableStateMapOf<String, User>()

    /** My groups, kept live from Firestore (groups where memberIds contains my uid). */
    val groups = mutableStateListOf<Group>()

    /** Expenses and payments of all my groups, kept live from groups/{id}/expenses and /payments. */
    val expenses = mutableStateListOf<Expense>()
    val payments = mutableStateListOf<Payment>()

    /** Invitations sent to my email (04, 10). */
    val invites = mutableStateListOf<Invite>()

    /** Invitations I sent, to any group (count on 25 Profile). */
    val sentInvites = mutableStateListOf<Invite>()

    /** Pending invitations of the group open on 12 Invite people, from any member. See [watchPendingInvites]. */
    val pendingInvites = mutableStateListOf<Invite>()

    /** My feed (04), newest first: stored ones from users/{uid}/notifications plus this device's sync results. */
    val notifications = mutableStateListOf<AppNotification>()
    private val storedNotifications = mutableListOf<AppNotification>()
    private val localNotifications = mutableListOf<AppNotification>()
    var settings by mutableStateOf(Settings())
        private set

    /** The device's real connection, reported by [watchNetwork] (see AppNavHost). Offline banners (NFR-03) show when false. */
    var isOnline by mutableStateOf(true)
        private set

    private var lastSyncedAt by mutableStateOf<Long?>(null)
    private var syncPrefs: SharedPreferences? = null

    /** True once the server has answered on the current connection, so our data is up to date. */
    private var serverReached = false

    /** When this device last had the server's data, for "Last synced" in the offline banner. */
    val lastSynced: String get() = lastSyncedAt?.let { syncTime(it) } ?: "Not yet"

    /** Changes saved on this device that the server hasn't confirmed yet (NFR-04). */
    val pendingRequests = mutableStateListOf<PendingRequest>()
    private val syncTracker = SyncTracker(pendingRequests)

    /** One-off feedback message shown as a snackbar (NFR-05, 06). Cleared once shown. */
    var feedback by mutableStateOf<String?>(null)
        private set

    private var nextId = 100
    private fun newId(prefix: String) = "$prefix${nextId++}"

    // ---------- Lookups ----------
    fun user(id: String): User = users[id] ?: User(id, UNKNOWN_USER, "")
    fun displayName(id: String): String = if (id == myId) "You" else user(id).name
    fun firstName(id: String): String = if (id == myId) "You" else user(id).name.substringBefore(" ")
    fun group(id: String): Group? = groups.find { it.id == id }
    fun membersOf(group: Group): List<User> = group.memberIds.map { user(it) }
    fun expense(id: String): Expense? = expenses.find { it.id == id }
    fun expensesIn(groupId: String): List<Expense> = expenses.filter { it.groupId == groupId }
    fun payment(id: String): Payment? = payments.find { it.id == id }
    fun paymentsIn(groupId: String): List<Payment> = payments.filter { it.groupId == groupId }
    fun invite(id: String): Invite? = invites.find { it.id == id }
    fun groupTotal(groupId: String): Long = expensesIn(groupId).sumOf { it.amount }

    // ---------- Access (01–03, 25, 28) ----------
    // Lazy so that creating AppViewModel() in a Compose @Preview doesn't touch Firebase.
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    /** The Firebase Auth uid of the logged-in user, or null when logged out. */
    var currentUid by mutableStateOf<String?>(null)
        private set

    /** My id in groups, expenses and payments: the Firebase uid, or [ME] in previews and tests. */
    val myId: String get() = currentUid ?: ME

    /** Live Firestore queries for the logged-in account; removed on log out. */
    private val sessionListeners = mutableListOf<ListenerRegistration>()
    private val requestedUsers = mutableSetOf<String>()

    /** Expense + payment listeners per group, started and stopped as groups come and go. */
    private val groupDataListeners = mutableMapOf<String, List<ListenerRegistration>>()

    /** Groups created here that the server doesn't have yet: it would refuse reading their expenses. */
    private val unsentGroupIds = mutableSetOf<String>()

    private val hasSession get() = currentUid != null

    /** True while a login / sign-up request is in flight (use it to show a spinner / disable buttons). */
    var isAuthLoading by mutableStateOf(false)
        private set

    /** True if Firebase already has a signed-in user (e.g. from a previous app launch). */
    fun isLoggedIn(): Boolean = auth.currentUser != null

    /**
     * Call once on startup to restore a previous session.
     * Returns true if a user was restored.
     */
    fun restoreSession(): Boolean {
        val firebaseUser = auth.currentUser ?: return false
        applyFirebaseUser(firebaseUser)
        return true
    }

    /**
     * Logs in with Firebase. [onResult] is called on the main thread with `null` on success,
     * or a user-friendly error message on failure.
     */
    fun logIn(email: String, password: String, onResult: (error: String?) -> Unit) {
        if (email.isBlank() || password.isBlank()) {
            onResult("Please enter your email and password.")
            return
        }
        isAuthLoading = true
        auth.signInWithEmailAndPassword(email.trim(), password)
            .addOnCompleteListener { task ->
                isAuthLoading = false
                // Only read task.result after checking isSuccessful: it throws if the task failed.
                val firebaseUser = if (task.isSuccessful) task.result?.user else null
                if (firebaseUser != null) {
                    applyFirebaseUser(firebaseUser)
                    onResult(null)
                } else {
                    onResult(authErrorMessage(task.exception))
                }
            }
    }

    /**
     * Creates a Firebase account and sets the display name. [onResult] is called on the main
     * thread with `null` on success, or a user-friendly error message on failure.
     */
    fun signUp(name: String, email: String, password: String, onResult: (error: String?) -> Unit) {
        if (name.isBlank() || email.isBlank() || password.isBlank()) {
            onResult("Please fill in all fields.")
            return
        }
        isAuthLoading = true
        auth.createUserWithEmailAndPassword(email.trim(), password)
            .addOnCompleteListener { createTask ->
                val firebaseUser = if (createTask.isSuccessful) createTask.result?.user else null
                if (firebaseUser == null) {
                    isAuthLoading = false
                    onResult(authErrorMessage(createTask.exception))
                    return@addOnCompleteListener
                }
                startSession(firebaseUser.uid, firebaseUser.email ?: email.trim())
                // Account exists; now store the display name on the Firebase profile.
                val profile = UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()
                firebaseUser.updateProfile(profile).addOnCompleteListener {
                    isAuthLoading = false
                    // Even if the profile update failed, the account was created, so still log in.
                    updateAccount(name.trim(), firebaseUser.email ?: email.trim())
                    onResult(null)
                }
            }
    }

    /**
     * 02 · Forgot password: Firebase emails a link to a web page where a new password is chosen.
     * [onResult] gets `null` on success, or a user-friendly error message. An unknown email also
     * counts as success, so the app doesn't reveal who has an account.
     */
    fun sendPasswordReset(email: String, onResult: (error: String?) -> Unit) {
        isAuthLoading = true
        auth.sendPasswordResetEmail(email.trim()).addOnCompleteListener { task ->
            isAuthLoading = false
            val sent = task.isSuccessful || task.exception is FirebaseAuthInvalidUserException
            onResult(if (sent) null else authErrorMessage(task.exception))
        }
    }

    fun logOut() {
        stopListening()
        auth.signOut()
        currentUid = null
        serverReached = false
        setLastSynced(null)
        unsentGroupIds.clear()
        currentUser = User(ME, "", "")
        groups.clear()
        invites.clear()
        sentInvites.clear()
        pendingInvites.clear()
        storedNotifications.clear()
        localNotifications.clear()
        refreshNotifications()
        users.clear()
        requestedUsers.clear()
    }

    override fun onCleared() {
        stopListening()
    }

    /** Copies the Firebase user's details into the app's own [User]. */
    private fun applyFirebaseUser(firebaseUser: FirebaseUser) {
        val email = firebaseUser.email.orEmpty()
        startSession(firebaseUser.uid, email)
        val name = firebaseUser.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@")
        updateAccount(name, email)
    }

    private fun authErrorMessage(e: Exception?): String = when (e) {
        is FirebaseAuthInvalidUserException -> "No account found with that email."
        is FirebaseAuthInvalidCredentialsException -> "Incorrect email or password."
        is FirebaseAuthUserCollisionException -> "An account with that email already exists."
        is FirebaseAuthWeakPasswordException -> "Password is too weak. Use at least 6 characters."
        is FirebaseNetworkException -> "Network error. Check your connection and try again."
        else -> e?.localizedMessage ?: "Something went wrong. Please try again."
    }

    fun updateAccount(name: String, email: String) {
        setAccount(name, email)
        sync("Account changes", saveProfile())
    }

    /**
     * Writes the logged-in user's profile to Firestore at users/{uid}, so other group members can
     * see their name. Merge keeps any other fields. Offline, Firestore queues the write itself.
     */
    private fun saveProfile(): Task<*>? {
        val uid = currentUid ?: return null
        return db.collection("users").document(uid)
            .set(mapOf("name" to currentUser.name, "email" to currentUser.email), SetOptions.merge())
            .onFailure("Couldn't save your profile. Please try again.")
    }

    private fun setAccount(name: String, email: String) {
        currentUser = User(myId, name, email)
        users[myId] = currentUser
    }

    private val invitesRef get() = db.collection("invites")

    /** Starts the live Firestore data for this account. */
    private fun startSession(uid: String, email: String) {
        stopListening()
        currentUid = uid
        val myGroups = db.collection("groups").whereArrayContains("memberIds", uid)
        sessionListeners += listen(myGroups, "Couldn't load your groups.", includeMetadata = true) { docs ->
            val loaded = docs.mapNotNull { groupFromFirestore(it.id, it.data) }.sortedBy { it.name.lowercase() }
            groups.replaceWith(loaded)
            loadUsers(loaded.flatMap { it.memberIds })
            listenToGroupData(loaded.map { it.id }.toSet() - unsentGroupIds)
        }
        sessionListeners += listen(invitesRef.whereEqualTo("email", normalizeEmail(email)), "Couldn't load your invitations.") { docs ->
            val loaded = docs.mapNotNull { inviteFromFirestore(it.id, it.data) }
            invites.replaceWith(loaded)
            loadUsers(loaded.flatMap { it.memberIds + it.fromUserId })
        }
        sessionListeners += listen(invitesRef.whereEqualTo("fromUserId", uid), "Couldn't load your sent invitations.") { docs ->
            sentInvites.replaceWith(docs.mapNotNull { inviteFromFirestore(it.id, it.data) })
        }
        val myFeed = notificationsRef(uid).orderBy("createdAt", Query.Direction.DESCENDING).limit(MAX_NOTIFICATIONS)
        sessionListeners += listen(myFeed, "Couldn't load your notifications.") { docs ->
            storedNotifications.clear()
            storedNotifications.addAll(docs.mapNotNull { notificationFromFirestore(it.id, it.data) })
            refreshNotifications()
            loadUsers(storedNotifications.mapNotNull { it.fromUserId })
        }
    }

    private fun stopListening() {
        sessionListeners.forEach { it.remove() }
        sessionListeners.clear()
        listenToGroupData(emptySet())
    }

    private fun expensesRef(groupId: String) = groupDoc(groupId).collection("expenses")
    private fun paymentsRef(groupId: String) = groupDoc(groupId).collection("payments")

    /** Starts expense/payment listeners for new groups in [groupIds] and stops those of groups I left. */
    private fun listenToGroupData(groupIds: Set<String>) {
        (groupDataListeners.keys - groupIds).forEach { groupId ->
            groupDataListeners.remove(groupId)?.forEach { it.remove() }
            expenses.removeAll { it.groupId == groupId }
            payments.removeAll { it.groupId == groupId }
        }
        (groupIds - groupDataListeners.keys).forEach { groupId ->
            // Errors here are expected when I've just been removed or the group was deleted: no message.
            // Forget the listeners so the next groups update starts them again if I'm still a member.
            val onError: (FirebaseFirestoreException) -> Unit = {
                groupDataListeners.remove(groupId)?.forEach { it.remove() }
            }
            groupDataListeners[groupId] = listOf(
                listen(expensesRef(groupId), onError = onError) { docs ->
                    val loaded = docs.mapNotNull { expenseFromFirestore(it.id, groupId, it.data) }.sortedBy { it.createdAt }
                    expenses.removeAll { it.groupId == groupId }
                    expenses.addAll(loaded)
                },
                listen(paymentsRef(groupId), onError = onError) { docs ->
                    val loaded = docs.mapNotNull { paymentFromFirestore(it.id, groupId, it.data) }.sortedBy { it.createdAt }
                    payments.removeAll { it.groupId == groupId }
                    payments.addAll(loaded)
                },
            )
        }
    }

    /**
     * Calls [onDocs] with the query's documents now and after every change (including my own offline
     * writes). On failure shows "[error] Please try again.", or calls [onError] instead.
     */
    private fun listen(
        query: Query,
        error: String = "",
        includeMetadata: Boolean = false,
        onError: ((FirebaseFirestoreException) -> Unit)? = null,
        onDocs: (List<DocumentSnapshot>) -> Unit,
    ): ListenerRegistration {
        val changes = if (includeMetadata) MetadataChanges.INCLUDE else MetadataChanges.EXCLUDE
        return query.addSnapshotListener(changes) { snapshot, e ->
            if (e != null) {
                if (onError != null) onError(e) else feedback = "$error Please try again."
                return@addSnapshotListener
            }
            if (snapshot?.metadata?.isFromCache == false) serverAnswered()
            onDocs(snapshot?.documents.orEmpty())
        }
    }

    private fun <T> SnapshotStateList<T>.replaceWith(items: List<T>) {
        clear()
        addAll(items)
    }

    /** Fetches the names of group members we haven't loaded yet (users/{uid}). */
    private fun loadUsers(ids: Collection<String>) {
        ids.toSet().filter { it != myId && requestedUsers.add(it) }.forEach { id ->
            db.collection("users").document(id).get()
                .addOnSuccessListener { users[id] = userFromFirestore(id, it.data) }
                .addOnFailureListener { requestedUsers.remove(id) } // try again on the next update
        }
    }

    /** Saves settings on this device. Set once from AppNavHost; stays null in previews. */
    private var settingsStore: SettingsStore? = null

    /** Loads the saved settings and saves future changes. */
    fun useSettingsStore(store: SettingsStore) {
        if (settingsStore != null) return
        settingsStore = store
        viewModelScope.launch { settings = store.load() }
    }

    fun saveSettings(newSettings: Settings) {
        settings = newSettings
        settingsStore?.let { store -> viewModelScope.launch { store.save(newSettings) } }
        feedback = "Settings saved on this device" // settings aren't stored in Firestore
    }

    private fun groupDoc(id: String) = db.collection("groups").document(id)

    // ---------- Notifications (04) ----------

    /** Only what the notification settings (27) allow. */
    fun visibleNotifications(): List<AppNotification> = notifications.filter { isShown(it.type, settings) }

    private fun refreshNotifications() {
        notifications.replaceWith((storedNotifications + localNotifications).sortedByDescending { it.createdAt })
    }

    private fun notificationsRef(uid: String) = db.collection("users").document(uid).collection("notifications")

    private val myFirstName get() = currentUser.name.substringBefore(" ").ifBlank { "Someone" }

    /**
     * Adds a notification for each of [recipients] except me to this batch, so it is sent together
     * with the change it describes (and queued with it while offline).
     */
    private fun WriteBatch.notify(
        recipients: Collection<String>,
        type: NotificationType,
        title: String,
        body: String,
        groupId: String,
        expenseId: String? = null,
    ): WriteBatch {
        val now = System.currentTimeMillis()
        recipients.toSet().filter { it != myId }.forEach { uid ->
            val ref = notificationsRef(uid).document()
            set(ref, AppNotification(ref.id, type, title, body, now, groupId, expenseId, fromUserId = myId).toFirestore())
        }
        return this
    }

    /** 20 · Remind member: tells [userId] how much they still owe me in this group. */
    fun remindMember(groupId: String, userId: String) {
        val group = group(groupId) ?: return
        val owed = DebtCalculation.outstanding(debts(groupId), userId, myId)
        if (owed <= 0L) return
        val sent = remote("Couldn't send the reminder. Please try again.") {
            db.batch()
                .notify(listOf(userId), NotificationType.REMINDER, "$myFirstName reminds you that you owe ${money(owed)}", group.name, groupId)
                .commit()
        }
        sync("Reminder", sent)
    }

    // ---------- Groups (05, 08, 09, 12) ----------
    // Each change is applied to the local list at once (so the next screen can show it), then written
    // to Firestore. The groups listener then replaces the local copy with the stored one.

    private fun <T> Task<T>.onFailure(message: String): Task<T> = addOnFailureListener { feedback = message }

    /** A new Firestore document id, or a local one when there's no session (previews, tests). */
    private fun newDocId(collection: () -> CollectionReference, localPrefix: String): String =
        if (hasSession) collection().document().id else newId(localPrefix)

    /** Runs a Firestore write only when logged in; [failure] is shown if the server refuses it. */
    private fun remote(failure: String, write: () -> Task<*>): Task<*>? =
        if (hasSession) write().onFailure(failure) else null

    fun createGroup(name: String, description: String, imageUri: String? = null): String {
        val ref = db.collection("groups").document()
        val group = Group(ref.id, name.trim(), description.trim(), listOf(myId), adminId = myId, imageUri = imageUri)
        groups.add(group)
        unsentGroupIds += group.id
        val sent = ref.set(group.toFirestore())
            .addOnSuccessListener {
                unsentGroupIds -= group.id
                listenToGroupData(groups.map { it.id }.toSet() - unsentGroupIds)
            }
            .onFailure("Couldn't create the group. Please try again.")
        sync("New group", sent)
        return group.id
    }

    fun updateGroup(id: String, name: String, description: String) {
        changeGroup(id) { it.copy(name = name.trim(), description = description.trim()) }
        val sent = groupDoc(id).update(mapOf("name" to name.trim(), "description" to description.trim()))
            .onFailure("Couldn't save the group changes. Please try again.")
        sync("Group changes", sent)
    }

    fun removeMember(groupId: String, userId: String) {
        if (!canRemoveMember(groupId, userId)) return
        val group = group(groupId) ?: return
        changeGroup(groupId) { it.copy(memberIds = it.memberIds - userId) }
        val sent = db.batch()
            .update(groupDoc(groupId), "memberIds", FieldValue.arrayRemove(userId))
            .notify(listOf(userId), NotificationType.GROUP, "You were removed from ${group.name}", "By $myFirstName", groupId)
            .commit()
            .onFailure("Couldn't remove the member. Please try again.")
        sync("Member removal", sent)
    }

    fun leaveGroup(groupId: String) {
        groups.removeAll { it.id == groupId }
        val sent = groupDoc(groupId).update("memberIds", FieldValue.arrayRemove(myId))
            .onFailure("Couldn't leave the group. Please try again.")
        sync("Leaving group", sent)
    }

    fun deleteGroup(groupId: String) {
        val group = group(groupId) ?: return
        groups.removeAll { it.id == groupId }
        expenses.removeAll { it.groupId == groupId }
        payments.removeAll { it.groupId == groupId }
        // Firestore doesn't delete subcollections with their parent, so delete the expenses, payments
        // and invites first and the group last: the rules check the group to allow those deletes.
        val lookups = listOf(
            expensesRef(groupId).get(),
            paymentsRef(groupId).get(),
            invitesRef.whereEqualTo("groupId", groupId).get(),
        )
        Tasks.whenAllComplete(lookups).addOnCompleteListener {
            val docs = lookups.filter { it.isSuccessful }.flatMap { task -> task.result.documents.map { it.reference } }
            // One batch holds at most 500 writes. Batches are sent in order, so the group still goes last.
            docs.chunked(500).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().onFailure("Couldn't delete the group. Please try again.")
            }
            // The rules check membership in the group as it was before this batch, so members can still be notified.
            val sent = db.batch()
                .delete(groupDoc(groupId))
                .notify(group.memberIds, NotificationType.GROUP, "$myFirstName deleted ${group.name}", "Its expenses and balances are gone", groupId)
                .commit()
                .onFailure("Couldn't delete the group. Please try again.")
            sync("Group deletion", sent)
        }
    }

    private fun changeGroup(id: String, change: (Group) -> Group) {
        val index = groups.indexOfFirst { it.id == id }
        if (index >= 0) groups[index] = change(groups[index])
    }

    // ---------- Invitations I send (12, 25) ----------

    /**
     * Keeps [pendingInvites] live for [groupId] while screen 12 is open.
     * Returns the function that stops it (call it when the screen closes).
     */
    fun watchPendingInvites(groupId: String): () -> Unit {
        if (currentUid == null) return {} // preview: keep the sample data
        pendingInvites.clear()
        val registration = listen(invitesRef.whereEqualTo("groupId", groupId), "Couldn't load pending invitations.") { docs ->
            pendingInvites.replaceWith(docs.mapNotNull { inviteFromFirestore(it.id, it.data) })
        }
        return {
            registration.remove()
            pendingInvites.clear()
        }
    }

    /** Why [email] can't be invited to the group right now, or null if it can. */
    fun inviteError(groupId: String, email: String): String? {
        val group = group(groupId) ?: return null
        return inviteEmailError(
            email = email,
            myEmail = currentUser.email,
            memberEmails = group.memberIds.map { user(it).email },
            pendingEmails = pendingInvites.filter { it.groupId == groupId }.map { it.email },
        )
    }

    /** Sends (or resends) an invite. It reaches whoever logs in or signs up with that email. */
    fun sendInvite(groupId: String, email: String) {
        val group = group(groupId) ?: return
        val invite = Invite(
            id = inviteId(groupId, email),
            groupId = groupId,
            groupName = group.name,
            description = group.description,
            fromUserId = myId,
            email = normalizeEmail(email),
            memberIds = group.memberIds,
        )
        val sent = invitesRef.document(invite.id).set(invite.toFirestore())
            .onFailure("Couldn't send the invitation. Please try again.")
        sync("Invite", sent)
    }

    /** 25 · Manage invites: withdraws an invite I sent, so it can no longer be accepted. */
    fun cancelInvite(inviteId: String) {
        sentInvites.removeAll { it.id == inviteId }
        val sent = invitesRef.document(inviteId).delete()
            .onFailure("Couldn't cancel the invitation. It may already have been answered.")
        sync("Invite cancellation", sent)
    }

    // ---------- Invitations I received (04, 10) ----------

    /** Adds me to the group and removes the invite, together, so I can't join without an invite. */
    fun acceptInvite(inviteId: String) {
        val invite = invite(inviteId) ?: return
        invites.remove(invite)
        val sent = db.batch()
            .update(groupDoc(invite.groupId), "memberIds", FieldValue.arrayUnion(myId))
            .delete(invitesRef.document(invite.id))
            .commit()
            .addOnSuccessListener { notifyJoined(invite.groupId) }
            .onFailure("Couldn't join ${invite.groupName}. The group may have been deleted – decline the invitation to remove it.")
        sync("Invite response", sent)
    }

    /** Once I'm a member I may read the group, so the current members (not the invite's old list) are told. */
    private fun notifyJoined(groupId: String) {
        groupDoc(groupId).get().addOnSuccessListener { doc ->
            val group = groupFromFirestore(doc.id, doc.data) ?: return@addOnSuccessListener
            db.batch()
                .notify(group.memberIds, NotificationType.MEMBER, "$myFirstName joined ${group.name}", "${group.memberIds.size} members now", groupId)
                .commit()
        }
    }

    fun declineInvite(inviteId: String) {
        invites.removeAll { it.id == inviteId }
        val sent = invitesRef.document(inviteId).delete().onFailure("Couldn't decline the invitation. Please try again.")
        sync("Invite response", sent)
    }

    // ---------- Expenses (13, 18, 19) ----------
    fun addExpense(
        groupId: String,
        description: String,
        amount: Long,
        paidById: String,
        splitBetween: List<String>,
        note: String,
        receiptUri: String?,
    ): String {
        val id = newDocId({ expensesRef(groupId) }, "e")
        val expense = Expense(id, groupId, description, amount, paidById, splitBetween, note, receiptUri, today(), System.currentTimeMillis())
        expenses.add(expense)
        val sent = remote("Couldn't save the expense. Please try again.") {
            db.batch()
                .set(expensesRef(groupId).document(id), expense.toFirestore())
                .notifyExpense(expense, "added")
                .commit()
        }
        sync("Expense", sent)
        return id
    }

    fun updateExpense(expense: Expense) {
        val index = expenses.indexOfFirst { it.id == expense.id }
        if (index >= 0) expenses[index] = expense
        val sent = remote("Couldn't save the expense changes. Please try again.") {
            db.batch()
                .set(expensesRef(expense.groupId).document(expense.id), expense.toFirestore())
                .notifyExpense(expense, "edited")
                .commit()
        }
        sync("Expense changes", sent)
    }

    /** "Maya added Groceries" / "Cabin weekend · $90.00" to everyone else in the group. */
    private fun WriteBatch.notifyExpense(expense: Expense, action: String): WriteBatch {
        val group = group(expense.groupId) ?: return this
        return notify(
            group.memberIds,
            NotificationType.EXPENSE,
            "$myFirstName $action ${expense.description}",
            "${group.name} · ${money(expense.amount)}",
            expense.groupId,
            expense.id,
        )
    }

    // ---------- Balances (07, 20–23) – the maths lives in DebtCalculation ----------
    fun paidBy(groupId: String, userId: String): Long = DebtCalculation.paidBy(userId, expensesIn(groupId))

    fun shareOf(groupId: String, userId: String): Long = DebtCalculation.shareOf(userId, expensesIn(groupId))

    /** Positive = others owe this person. Negative = this person owes others. */
    fun netBalance(groupId: String, userId: String): Long =
        DebtCalculation.netBalance(userId, expensesIn(groupId), paymentsIn(groupId))

    fun myNet(groupId: String): Long = netBalance(groupId, myId)

    /** Who should pay whom in this group – the transaction list. */
    fun debts(groupId: String): List<Debt> {
        val group = group(groupId) ?: return emptyList()
        return DebtCalculation.settleUp(DebtCalculation.netBalances(group.memberIds, expensesIn(groupId), paymentsIn(groupId)))
    }

    /** The most I can pay [toId] in this group: paying more than this is not allowed. */
    /** Members can only be removed when settled up, otherwise their debts would vanish (09). */
    fun canRemoveMember(groupId: String, userId: String): Boolean = netBalance(groupId, userId) == 0L

    fun outstanding(groupId: String, toId: String): Long = DebtCalculation.outstanding(debts(groupId), myId, toId)

    /** Records my payment to [toId]. Returns null (and records nothing) if it is zero or more than I owe. */
    fun recordPayment(groupId: String, toId: String, amount: Long): String? {
        if (!DebtCalculation.isValidPayment(amount, outstanding(groupId, toId))) return null
        val id = newDocId({ paymentsRef(groupId) }, "p")
        val payment = Payment(id, groupId, myId, toId, amount, today(), System.currentTimeMillis())
        payments.add(payment)
        val sent = remote("Couldn't record the payment. Please try again.") {
            db.batch()
                .set(paymentsRef(groupId).document(id), payment.toFirestore())
                .notify(listOf(toId), NotificationType.PAYMENT, "$myFirstName paid you ${money(amount)}", group(groupId)?.name.orEmpty(), groupId)
                .commit()
        }
        sync("Payment", sent)
        return id
    }

    fun allSettled(): Boolean = groups.all { myNet(it.id) == 0L }

    // ---------- Offline + retry (shared behavior, NFR-01–07) ----------

    /**
     * Reports a change that was already applied locally (NFR-02, 03). Firestore sends [sent] now, or
     * keeps it on the device and retries by itself once the connection is back (NFR-01).
     * [sent] is null without a session (previews, unit tests): then only the message is shown.
     */
    private fun sync(description: String, sent: Task<*>?) {
        feedback = if (isOnline) {
            "$description saved" // NFR-05
        } else {
            "$description couldn't be sent – saved on this device, will retry automatically" // NFR-06
        }
        if (sent == null) return
        val request = syncTracker.started(description, isOnline) // NFR-04: counted until confirmed
        sent.addOnCompleteListener {
            if (it.isSuccessful) serverAnswered()
            reportSynced(syncTracker.finished(request, it.isSuccessful))
        }
    }

    /** NFR-07: once everything that waited for the connection has reached the server, say so. */
    private fun reportSynced(synced: List<String>) {
        if (synced.isEmpty()) return
        val count = if (synced.size == 1) "1 change" else "${synced.size} changes"
        localNotifications += AppNotification(
            newId("n"),
            NotificationType.SYNC,
            "Sync succeeded",
            "$count made while offline synced in the background: " + synced.joinToString() + ".",
            System.currentTimeMillis(),
        )
        refreshNotifications()
        feedback = "Back online – $count synced"
    }

    fun feedbackShown() {
        feedback = null
    }

    /** Called by [watchNetwork] when Wi-Fi / mobile data / airplane mode changes. */
    fun setDeviceOnline(online: Boolean) {
        val wasOnline = isOnline
        isOnline = online
        if (wasOnline && !online) {
            // Live data was up to date until now. If the server never answered, keep the older time.
            if (serverReached) setLastSynced(System.currentTimeMillis())
            serverReached = false
            syncTracker.connectionLost()
        }
    }

    /** Loads the last sync time from [prefs], so it is still known when the app is opened offline. */
    fun restoreLastSynced(prefs: SharedPreferences) {
        syncPrefs = prefs
        if (lastSyncedAt == null) lastSyncedAt = prefs.getLong(LAST_SYNCED, 0L).takeIf { it > 0L }
    }

    private fun serverAnswered() {
        if (!isOnline || !hasSession) return
        serverReached = true
        setLastSynced(System.currentTimeMillis())
    }

    private fun setLastSynced(time: Long?) {
        lastSyncedAt = time
        syncPrefs?.edit { if (time == null) remove(LAST_SYNCED) else putLong(LAST_SYNCED, time) }
    }
}
