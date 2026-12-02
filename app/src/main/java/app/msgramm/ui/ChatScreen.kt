package app.msgramm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.msgramm.td.ChatItem
import app.msgramm.td.MsgItem

@Composable
fun ChatScreen(
    chat: ChatItem?,
    messages: List<MsgItem>,
    onBack: () -> Unit,
    onSend: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val blur by rememberScrollBlur(listState)
    var input by remember { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme

    Column(modifier = Modifier.fillMaxSize()) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceVariant)
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable { onBack() },
                contentAlignment = Alignment.Center,
            ) {
                Text("←", fontSize = 24.sp)
            }
            Spacer(Modifier.width(6.dp))
            Avatar(title = chat?.title ?: "?", photoPath = chat?.photoPath, size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                text = chat?.title ?: "Чат",
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Messages (newest at the bottom)
        LazyColumn(
            state = listState,
            reverseLayout = true,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .scrollBlur(blur),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(messages.asReversed(), key = { it.id }) { msg ->
                Bubble(msg = msg, modifier = Modifier.animateItem())
            }
        }

        // Input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Сообщение") },
                shape = RoundedCornerShape(28.dp),
                maxLines = 5,
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    focusedContainerColor = colors.surfaceVariant,
                    unfocusedContainerColor = colors.surfaceVariant,
                ),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(WavyShape())
                    .background(colors.primary)
                    .clickable {
                        if (input.isNotBlank()) {
                            onSend(input)
                            input = ""
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("➤", color = colors.onPrimary, fontSize = 22.sp)
            }
        }
    }
}

@Composable
private fun Bubble(msg: MsgItem, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val bg = when {
        msg.deleted -> Color(0xFF3A1D22)
        msg.outgoing -> colors.primaryContainer
        else -> colors.surfaceVariant
    }
    val shape = RoundedCornerShape(
        20.dp,
        20.dp,
        if (msg.outgoing) 6.dp else 20.dp,
        if (msg.outgoing) 20.dp else 6.dp,
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.outgoing) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(shape)
                .background(bg)
                .then(
                    if (msg.deleted) Modifier.border(1.dp, Color(0x99FF5252), shape) else Modifier,
                )
                .padding(horizontal = 14.dp, vertical = 9.dp),
        ) {
            if (msg.deleted) {
                Text("🗑 удалено", color = Color(0xFFFF8A80), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(text = msg.text, fontSize = 16.sp)
            Text(
                text = formatTime(msg.date),
                color = colors.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}
