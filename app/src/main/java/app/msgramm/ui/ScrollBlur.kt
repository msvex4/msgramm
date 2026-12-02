package app.msgramm.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Blur radius that grows with scroll speed and fades out when scrolling stops.
 * (Real blur works on Android 12+; older versions simply show no blur.)
 */
@Composable
fun rememberScrollBlur(state: LazyListState): State<Float> {
    val blur = remember { Animatable(0f) }

    LaunchedEffect(state) {
        var lastIndex = state.firstVisibleItemIndex
        var lastOffset = state.firstVisibleItemScrollOffset
        var lastTime = System.nanoTime()
        snapshotFlow { state.firstVisibleItemIndex to state.firstVisibleItemScrollOffset }
            .collect { (index, offset) ->
                val now = System.nanoTime()
                val dtMs = ((now - lastTime) / 1_000_000f).coerceAtLeast(1f)
                val items = state.layoutInfo.visibleItemsInfo
                val avgSize = if (items.isEmpty()) 200 else items.sumOf { it.size } / items.size
                val delta = (index - lastIndex) * avgSize + (offset - lastOffset)
                lastIndex = index
                lastOffset = offset
                lastTime = now
                val speed = abs(delta) / dtMs // pixels per millisecond
                val target = ((speed - 3f) * 1.2f).coerceIn(0f, 8f)
                blur.animateTo(target, tween(120))
            }
    }

    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.collect { scrolling ->
            if (!scrolling) blur.animateTo(0f, tween(250))
        }
    }

    return blur.asState()
}

fun Modifier.scrollBlur(radius: Float): Modifier =
    if (radius > 0.5f) this.blur(radius.dp) else this
