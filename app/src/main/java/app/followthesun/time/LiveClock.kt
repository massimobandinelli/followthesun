package app.followthesun.time

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.time.Instant

// README: "the view updates every 20 s" while in live mode.
private const val TICK_MS = 20_000L

/**
 * The current instant, refreshed every 20s while the app is in the
 * foreground. Ticking is scoped to RESUMED via repeatOnLifecycle — a plain
 * `while(true) { delay(...) }` in a LaunchedEffect keeps running even when
 * backgrounded, since composition pausing doesn't cancel already-launched
 * coroutines; that was waking the CPU every 20s for no visible reason.
 */
@Composable
fun rememberLiveNow(): State<Instant> {
    val state = remember { mutableStateOf(Instant.now()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                state.value = Instant.now()
                delay(TICK_MS)
            }
        }
    }

    return state
}
