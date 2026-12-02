package app.msgramm.td

import android.content.Context
import android.os.Build
import app.msgramm.BuildConfig
import dev.g000sha256.tdl.TdlClient
import dev.g000sha256.tdl.TdlResult
import dev.g000sha256.tdl.dto.AuthorizationState
import dev.g000sha256.tdl.dto.AuthorizationStateReady
import dev.g000sha256.tdl.dto.AuthorizationStateWaitCode
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPassword
import dev.g000sha256.tdl.dto.AuthorizationStateWaitPhoneNumber
import dev.g000sha256.tdl.dto.AuthorizationStateWaitTdlibParameters
import dev.g000sha256.tdl.dto.Chat
import dev.g000sha256.tdl.dto.FormattedText
import dev.g000sha256.tdl.dto.InputMessageText
import dev.g000sha256.tdl.dto.Message
import dev.g000sha256.tdl.dto.MessageAnimation
import dev.g000sha256.tdl.dto.MessageContent
import dev.g000sha256.tdl.dto.MessageDocument
import dev.g000sha256.tdl.dto.MessagePhoto
import dev.g000sha256.tdl.dto.MessageSticker
import dev.g000sha256.tdl.dto.MessageText
import dev.g000sha256.tdl.dto.MessageVideo
import dev.g000sha256.tdl.dto.MessageVideoNote
import dev.g000sha256.tdl.dto.MessageVoiceNote
import dev.g000sha256.tdl.dto.Update
import dev.g000sha256.tdl.dto.UpdateAuthorizationState
import dev.g000sha256.tdl.dto.UpdateChatLastMessage
import dev.g000sha256.tdl.dto.UpdateChatReadInbox
import dev.g000sha256.tdl.dto.UpdateChatTitle
import dev.g000sha256.tdl.dto.UpdateDeleteMessages
import dev.g000sha256.tdl.dto.UpdateFile
import dev.g000sha256.tdl.dto.UpdateMessageSendSucceeded
import dev.g000sha256.tdl.dto.UpdateNewChat
import dev.g000sha256.tdl.dto.UpdateNewMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * The ONLY file that talks to TDLib. If the library API changes (it can, even in
 * patch releases), fixes belong here and nowhere else.
 */
class TdRepository(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val client = TdlClient.create()

    val authState = MutableStateFlow<AuthState>(AuthState.Loading)
    val lastError = MutableStateFlow<String?>(null)
    val chatList = MutableStateFlow<List<ChatItem>>(emptyList())
    val messages = MutableStateFlow<List<MsgItem>>(emptyList())

    private val chats = ConcurrentHashMap<Long, ChatItem>()
    private val avatarFiles = ConcurrentHashMap<Int, Long>() // fileId -> chatId
    private val history = HashMap<Long, MutableList<MsgItem>>() // guarded by `history`
    @Volatile private var currentChatId = 0L
    @Volatile private var paramsSent = false

    // ---------------------------------------------------------------- start

    fun start() {
        // Updates must be collected before the first request is sent.
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            client.allUpdates.collect { update -> handle(update) }
        }
        scope.launch {
            val state = client.getAuthorizationState().valueOrNull()
            if (state != null) onAuth(state)
        }
    }

    // ----------------------------------------------------------- auth calls

    fun sendPhone(phone: String) {
        scope.launch {
            lastError.value = null
            client.setAuthenticationPhoneNumber(phoneNumber = phone.trim(), settings = null).valueOrNull()
        }
    }

    fun sendCode(code: String) {
        scope.launch {
            lastError.value = null
            client.checkAuthenticationCode(code = code.trim()).valueOrNull()
        }
    }

    fun sendPassword(password: String) {
        scope.launch {
            lastError.value = null
            client.checkAuthenticationPassword(password = password).valueOrNull()
        }
    }

    // ---------------------------------------------------------------- chats

    fun openChat(id: Long) {
        currentChatId = id
        scope.launch {
            publishMessages()
            fetchHistory(id)
            // TDLib sometimes returns only a few cached messages on the first call.
            val loaded = synchronized(history) { history[id]?.size ?: 0 }
            if (loaded < 5) {
                delay(400)
                fetchHistory(id)
            }
        }
    }

    fun closeChat() {
        currentChatId = 0L
        messages.value = emptyList()
    }

    fun sendText(chatId: Long, text: String) {
        if (text.isBlank()) return
        scope.launch {
            client.sendMessage(
                chatId = chatId,
                inputMessageContent = InputMessageText(
                    text = FormattedText(text = text, entities = emptyArray()),
                    linkPreviewOptions = null,
                    clearDraft = true,
                ),
            ).valueOrNull()
        }
    }

    // -------------------------------------------------------------- updates

    private suspend fun handle(update: Update) {
        when (update) {
            is UpdateAuthorizationState -> onAuth(update.authorizationState)
            is UpdateNewChat -> upsertChat(update.chat)
            is UpdateChatLastMessage -> {
                val old = chats[update.chatId] ?: return
                val last = update.lastMessage
                chats[update.chatId] = old.copy(
                    lastText = if (last != null) preview(last.content) else "",
                    date = last?.date ?: 0,
                )
                publishChats()
            }
            is UpdateChatReadInbox -> {
                val old = chats[update.chatId] ?: return
                chats[update.chatId] = old.copy(unread = update.unreadCount)
                publishChats()
            }
            is UpdateChatTitle -> {
                val old = chats[update.chatId] ?: return
                chats[update.chatId] = old.copy(title = update.title)
                publishChats()
            }
            is UpdateFile -> {
                val chatId = avatarFiles[update.file.id] ?: return
                val old = chats[chatId] ?: return
                if (update.file.local.isDownloadingCompleted) {
                    chats[chatId] = old.copy(photoPath = update.file.local.path)
                    publishChats()
                }
            }
            is UpdateNewMessage -> onNewMessage(update.message)
            is UpdateMessageSendSucceeded -> onSendSucceeded(update.oldMessageId, update.message)
            is UpdateDeleteMessages -> {
                // Real deletion by the sender: keep the message and mark it.
                if (update.isPermanent && !update.fromCache) {
                    markDeleted(update.chatId, update.messageIds.toSet())
                }
            }
            else -> Unit
        }
    }

    private suspend fun onAuth(state: AuthorizationState) {
        when (state) {
            is AuthorizationStateWaitTdlibParameters -> {
                if (paramsSent) return
                paramsSent = true
                val dir = context.filesDir.absolutePath + "/tdlib"
                java.io.File(dir).mkdirs()
                client.setTdlibParameters(
                    useTestDc = false,
                    databaseDirectory = dir,
                    filesDirectory = dir,
                    databaseEncryptionKey = ByteArray(0),
                    useFileDatabase = true,
                    useChatInfoDatabase = true,
                    useMessageDatabase = true,
                    useSecretChats = false,
                    apiId = BuildConfig.TG_API_ID,
                    apiHash = BuildConfig.TG_API_HASH,
                    systemLanguageCode = Locale.getDefault().language.ifEmpty { "en" },
                    deviceModel = Build.MODEL,
                    systemVersion = Build.VERSION.RELEASE,
                    applicationVersion = BuildConfig.VERSION_NAME,
                ).valueOrNull()
            }
            is AuthorizationStateWaitPhoneNumber -> authState.value = AuthState.WaitPhone
            is AuthorizationStateWaitCode -> authState.value = AuthState.WaitCode
            is AuthorizationStateWaitPassword -> authState.value = AuthState.WaitPassword(state.passwordHint)
            is AuthorizationStateReady -> {
                authState.value = AuthState.Ready
                loadAllChats()
            }
            else -> authState.value = AuthState.Other(state::class.simpleName ?: "?")
        }
    }

    private suspend fun loadAllChats() {
        repeat(10) {
            // chatList = null means the main chat list
            val result = client.loadChats(chatList = null, limit = 100)
            if (result !is TdlResult.Success) return
        }
    }

    private fun upsertChat(chat: Chat) {
        val small = chat.photo?.small
        val doneFile = small?.local?.takeIf { it.isDownloadingCompleted && it.path.isNotEmpty() }
        if (small != null && doneFile == null && small.id != 0) {
            avatarFiles[small.id] = chat.id
            scope.launch {
                client.downloadFile(
                    fileId = small.id,
                    priority = 8,
                    offset = 0L,
                    limit = 0L,
                    synchronous = false,
                ).valueOrNull()
            }
        }
        val last = chat.lastMessage
        chats[chat.id] = ChatItem(
            id = chat.id,
            title = chat.title,
            lastText = if (last != null) preview(last.content) else "",
            date = last?.date ?: 0,
            unread = chat.unreadCount,
            photoPath = doneFile?.path,
        )
        publishChats()
    }

    // ------------------------------------------------------------- messages

    private suspend fun fetchHistory(chatId: Long) {
        val result = client.getChatHistory(
            chatId = chatId,
            fromMessageId = 0L,
            offset = 0,
            limit = 50,
            onlyLocal = false,
        ).valueOrNull() ?: return
                val fresh = result.messages.filterNotNull().map { toMsg(it) }
        synchronized(history) {
            val list = history.getOrPut(chatId) { mutableListOf() }
            val known = list.map { it.id }.toHashSet()
            fresh.forEach { if (it.id !in known) list.add(it) }
            list.sortBy { it.id }
        }
        publishMessages()
    }

    private fun onNewMessage(message: Message) {
        synchronized(history) {
            val list = history.getOrPut(message.chatId) { mutableListOf() }
            if (list.none { it.id == message.id }) list.add(toMsg(message))
            list.sortBy { it.id }
        }
        if (message.chatId == currentChatId) publishMessages()
    }

    private fun onSendSucceeded(oldId: Long, message: Message) {
        synchronized(history) {
            val list = history.getOrPut(message.chatId) { mutableListOf() }
            list.removeAll { it.id == oldId }
            if (list.none { it.id == message.id }) list.add(toMsg(message))
            list.sortBy { it.id }
        }
        if (message.chatId == currentChatId) publishMessages()
    }

    private fun markDeleted(chatId: Long, ids: Set<Long>) {
        synchronized(history) {
            val list = history[chatId] ?: return
            for (i in list.indices) {
                if (list[i].id in ids) list[i] = list[i].copy(deleted = true)
            }
        }
        if (chatId == currentChatId) publishMessages()
    }

    private fun toMsg(m: Message) = MsgItem(
        id = m.id,
        text = preview(m.content),
        outgoing = m.isOutgoing,
        date = m.date,
        deleted = false,
    )

    private fun preview(content: MessageContent): String = when (content) {
        is MessageText -> content.text.text
        is MessagePhoto -> "📷 Фото"
        is MessageVideo -> "🎬 Видео"
        is MessageVoiceNote -> "🎤 Голосовое"
        is MessageVideoNote -> "⭕ Кружок"
        is MessageSticker -> "Стикер"
        is MessageAnimation -> "GIF"
        is MessageDocument -> "📎 Файл"
        else -> "Сообщение"
    }

    // -------------------------------------------------------------- publish

    private fun publishChats() {
        chatList.value = chats.values.sortedByDescending { it.date }
    }

    private fun publishMessages() {
        val id = currentChatId
        val snapshot = synchronized(history) { history[id]?.toList().orEmpty() }
        messages.value = snapshot
    }

    private fun <T> TdlResult<T>.valueOrNull(): T? = when (this) {
        is TdlResult.Success -> result
        is TdlResult.Failure -> {
            lastError.value = "$code: $message"
            null
        }
        else -> null
    }
}
