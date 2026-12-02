package app.msgramm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.msgramm.td.AuthState

@Composable
fun AuthScreen(
    state: AuthState,
    error: String?,
    onPhone: (String) -> Unit,
    onCode: (String) -> Unit,
    onPassword: (String) -> Unit,
) {
    var text by remember(state) { mutableStateOf("") }
    // Reset the "sending" flag when the step or the error changes.
    var busy by remember(state, error) { mutableStateOf(false) }

    val title: String
    val subtitle: String
    val label: String
    val hint: String
    val keyboard: KeyboardType
    val transform: VisualTransformation
    when (state) {
        is AuthState.WaitCode -> {
            title = "Код подтверждения"
            subtitle = "Мы отправили его в Telegram на другом устройстве или по SMS"
            label = "Код"
            hint = ""
            keyboard = KeyboardType.Number
            transform = VisualTransformation.None
        }
        is AuthState.WaitPassword -> {
            title = "Облачный пароль"
            subtitle = "Включена двухэтапная проверка"
            label = "Пароль"
            hint = if (state.hint.isNotEmpty()) "Подсказка: ${state.hint}" else ""
            keyboard = KeyboardType.Password
            transform = PasswordVisualTransformation()
        }
        else -> {
            title = "Вход"
            subtitle = "Введите номер телефона"
            label = "Номер телефона"
            hint = "В международном формате, например +7…"
            keyboard = KeyboardType.Phone
            transform = VisualTransformation.None
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1B3A57), Color(0xFF0A1220)))),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "msgramm",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Telegram, настроенный под вас",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 16.sp,
            )
            Spacer(Modifier.height(32.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(32.dp))
                    .background(Color(0xCC111827))
                    .padding(24.dp),
            ) {
                Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                Spacer(Modifier.height(20.dp))

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(label) },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    visualTransformation = transform,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboard),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (hint.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
                if (!error.isNullOrEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(error, color = Color(0xFFFF8A80), fontSize = 13.sp)
                }
                Spacer(Modifier.height(18.dp))

                Button(
                    onClick = {
                        busy = true
                        when (state) {
                            is AuthState.WaitCode -> onCode(text)
                            is AuthState.WaitPassword -> onPassword(text)
                            else -> onPhone(text)
                        }
                    },
                    enabled = text.isNotBlank() && !busy,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    Text(if (busy) "Подождите…" else "Далее  →", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Неофициальный клиент Telegram",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
            )
        }
    }
}
