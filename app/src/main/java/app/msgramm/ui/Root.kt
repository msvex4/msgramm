package app.msgramm.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.msgramm.BuildConfig
import app.msgramm.td.AuthState
import app.msgramm.td.TdRepository

@Composable
fun Root(repo: TdRepository) {
    val auth by repo.authState.collectAsStateWithLifecycle()
    val error by repo.lastError.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (BuildConfig.TG_API_ID == 0) {
            CenterMessage(
                "Не задан api_id.\nДобавь секреты TG_API_ID и TG_API_HASH в GitHub и пересобери приложение.",
            )
            return@Box
        }
        AnimatedContent(
            targetState = auth,
            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) },
            label = "auth",
        ) { state ->
            when (state) {
                is AuthState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator()
                }
                is AuthState.WaitPhone,
                is AuthState.WaitCode,
                is AuthState.WaitPassword -> AuthScreen(
                    state = state,
                    error = error,
                    onPhone = repo::sendPhone,
                    onCode = repo::sendCode,
                    onPassword = repo::sendPassword,
                )
                is AuthState.Ready -> MainContent(repo)
                is AuthState.Other -> CenterMessage(
                    "Этот способ входа пока не поддерживается (${state.name}).",
                )
            }
        }
    }
}

@Composable
private fun MainContent(repo: TdRepository) {
    val chats by repo.chatList.collectAsStateWithLifecycle()
    val messages by repo.messages.collectAsStateWithLifecycle()
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }

    BackHandler(enabled = openId != null) { openId = null }

    LaunchedEffect(openId) {
        val id = openId
        if (id != null) repo.openChat(id) else repo.closeChat()
    }
    DisposableEffect(Unit) {
        onDispose { repo.closeChat() }
    }

    AnimatedContent(
        targetState = openId,
        transitionSpec = {
            if (targetState != null) {
                slideInHorizontally(tween(320)) { it } + fadeIn(tween(320)) togetherWith
                    slideOutHorizontally(tween(320)) { -it / 4 } + fadeOut(tween(200))
            } else {
                slideInHorizontally(tween(320)) { -it / 4 } + fadeIn(tween(320)) togetherWith
                    slideOutHorizontally(tween(320)) { it } + fadeOut(tween(200))
            }
        },
        label = "nav",
    ) { id ->
        if (id == null) {
            ChatListScreen(chats = chats, onOpen = { openId = it.id })
        } else {
            ChatScreen(
                chat = chats.firstOrNull { it.id == id },
                messages = messages,
                onBack = { openId = null },
                onSend = { repo.sendText(id, it) },
            )
        }
    }
}

@Composable
private fun CenterMessage(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
        Text(text = text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
