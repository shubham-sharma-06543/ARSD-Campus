package com.arsdportal.data

/**
 * What the student has answered about each permission, and how many times Android has been asked.
 *
 * Android shows its own permission dialog at most twice; after that the system refuses to show it
 * again and only a settings screen can change the answer. Asking therefore never stops, but the
 * mechanism changes: the system dialog while it is still available, and the app's own card with a
 * settings button after that. Both are recorded here, so the app never asks the same question
 * twice in a visit and never forgets what was already answered.
 */
object PermissionBook {

    const val ANSWER_ALLOWED = "allowed"
    const val ANSWER_DECLINED = "declined"

    /** The student's last answer, or blank when they have never been asked. */
    fun answer(store: SecureStore, id: String): String = store.permissionAnswer(id)

    fun isAnswered(store: SecureStore, id: String): Boolean = answer(store, id).isNotBlank()

    fun record(store: SecureStore, id: String, allowed: Boolean) {
        store.setPermissionAnswer(id, allowed)
    }

    fun noteSystemAsk(store: SecureStore, id: String) {
        store.setPermissionAskCount(id, store.permissionAskCount(id) + 1)
    }

    fun systemAskCount(store: SecureStore, id: String): Int = store.permissionAskCount(id)

    /**
     * True while Android will still show its own dialog for this one. After two asks it will not,
     * and the app has to send the student to the setting instead of asking again into silence.
     */
    fun canUseSystemDialog(store: SecureStore, id: String): Boolean = systemAskCount(store, id) < 2

    /**
     * The next permission worth asking about, or null when there is nothing to ask. One at a time,
     * in the order the list gives, and only for a permission that is off and has no recorded
     * answer yet.
     */
    fun nextAsk(
        context: android.content.Context,
        store: SecureStore,
        answeredThisVisit: Collection<String>
    ): AppPermission? = AppPermissions.all.firstOrNull { permission ->
        permission.askable &&
            permission.id !in answeredThisVisit &&
            !isAnswered(store, permission.id) &&
            AppPermissions.status(context, permission.id) == PermissionStatus.Missing
    }
}
