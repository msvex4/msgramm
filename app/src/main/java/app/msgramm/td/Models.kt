package app.msgramm.td

/** Plain models for the UI. Nothing here touches TDLib. */

sealed interface AuthState {
    data object Loading : AuthState
    data object WaitPhone : AuthState
    data object WaitCode : AuthState
    data class WaitPassword(val hint: String) : AuthState
    data object Ready : AuthState
    data class Other(val name: String) : AuthState
}

data class ChatItem(
    val id: Long,
    val title: String,
    val lastText: String,
    val date: Int,
    val unread: Int,
    val photoPath: String?,
)

data class MsgItem(
    val id: Long,
    val text: String,
    val outgoing: Boolean,
    val date: Int,
    /** The sender deleted it, but we kept it and show it marked. */
    val deleted: Boolean,
)
