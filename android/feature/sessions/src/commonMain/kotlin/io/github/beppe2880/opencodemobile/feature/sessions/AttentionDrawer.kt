package io.github.beppe2880.opencodemobile.feature.sessions

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ViewCarousel
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.beppe2880.opencodemobile.core.ui.components.OcButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcIconButton
import io.github.beppe2880.opencodemobile.core.ui.components.OcSectionHeader
import io.github.beppe2880.opencodemobile.core.ui.platform.OcBackHandler
import io.github.beppe2880.opencodemobile.core.ui.theme.OcSpacing
import io.github.beppe2880.opencodemobile.core.ui.theme.OcTheme
import io.github.beppe2880.opencodemobile.feature.sessions.resources.Res
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_close
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_group_waiting
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_view_attention
import io.github.beppe2880.opencodemobile.feature.sessions.resources.review_queue_view_attention_count
import io.github.beppe2880.opencodemobile.feature.sessions.resources.sessions_unread_count
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

/** SwipeToDismissBox also consumes rightward drags at its resting anchor. Claim just that direction. */
internal fun Modifier.swipeToWaiting(open: (() -> Unit)?): Modifier = if (open == null) this else pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var dragging = false
        while (true) {
            val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
            val delta = change.position - down.position
            if (!dragging) {
                if (abs(delta.y) > viewConfiguration.touchSlop || delta.x < -viewConfiguration.touchSlop) break
                dragging = delta.x > viewConfiguration.touchSlop
            }
            if (dragging) change.consume()
            if (!change.pressed) {
                if (dragging && delta.x > 56.dp.toPx()) open()
                break
            }
        }
    }
}

@Composable
internal fun AttentionDrawer(
    state: SessionsState,
    enabled: Boolean,
    onEvent: (SessionsEvent) -> Unit,
    now: Long,
    modifier: Modifier,
    content: @Composable (open: (() -> Unit)?) -> Unit,
) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val sessions = if (enabled) state.attentionSessions else emptyList()
    val open: () -> Unit = { scope.launch { drawer.open() } }
    val close: () -> Unit = { scope.launch { drawer.close() } }
    LaunchedEffect(sessions.isEmpty(), state.serverId) {
        if (sessions.isEmpty()) drawer.snapTo(DrawerValue.Closed)
    }
    OcBackHandler(enabled = drawer.isOpen, onBack = close)
    ModalNavigationDrawer(
        drawerState = drawer,
        gesturesEnabled = drawer.isOpen,
        modifier = modifier,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.fillMaxWidth(.88f).testTag("waiting_drawer"),
                drawerContainerColor = OcTheme.colors.bgBase,
            ) {
                Row(
                    Modifier.padding(horizontal = OcSpacing.gutter, vertical = OcSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OcSpacing.sm),
                ) {
                    Text(
                        stringResource(Res.string.review_queue_view_attention_count, sessions.size),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        color = OcTheme.colors.textBase,
                    )
                    OcIconButton(
                        icon = Icons.Outlined.Close,
                        contentDescription = stringResource(Res.string.review_queue_close),
                        onClick = close,
                        modifier = Modifier.testTag("waiting_drawer_close"),
                    )
                }
                LazyColumn(Modifier.weight(1f)) {
                    sessions.groupBy { it.id in state.waiting }.forEach { (waiting, rows) ->
                        item(key = "attention-$waiting") {
                            val title = if (waiting) Res.string.review_queue_group_waiting else Res.string.sessions_unread_count
                            OcSectionHeader(stringResource(title, rows.size), Modifier.testTag("attention_group_$waiting"))
                        }
                        items(rows, key = { it.id }) { session ->
                            val select = {
                                close()
                                onEvent(SessionsEvent.Open(session.id))
                            }
                            SessionRow(
                                session = session,
                                running = session.id in state.running,
                                selected = false,
                                now = now,
                                onClick = select,
                                onLongClick = select,
                                onSwipeDelete = {},
                                swipeToDelete = false,
                                compact = true,
                                waiting = state.waiting[session.id],
                                markedUnread = session.id in state.manualUnread,
                            )
                        }
                    }
                }
                OcButton(
                    text = stringResource(Res.string.review_queue_view_attention),
                    leadingIcon = Icons.Outlined.ViewCarousel,
                    onClick = { onEvent(SessionsEvent.StartReview) },
                    enabled = sessions.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().padding(OcSpacing.gutter).testTag("waiting_review"),
                )
            }
        },
    ) {
        content(open.takeIf { sessions.isNotEmpty() })
    }
}
