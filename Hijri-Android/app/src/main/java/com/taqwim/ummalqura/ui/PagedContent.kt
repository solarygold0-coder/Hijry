package com.taqwim.ummalqura.ui

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.taqwim.ummalqura.tr
import kotlinx.coroutines.launch

@Composable
internal fun PageButtons(previous: Boolean, next: Boolean, move: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton(enabled = previous, onClick = { move(-1) }) { Text(tr("السابق", "Previous")) }
        TextButton(enabled = next, onClick = { move(1) }) { Text(tr("التالي", "Next")) }
    }
}

@Composable
internal fun LazyPageButtons(state: LazyListState) {
    if (!state.canScrollBackward && !state.canScrollForward) return
    val scope = rememberCoroutineScope()
    PageButtons(state.canScrollBackward, state.canScrollForward) { direction ->
        scope.launch {
            val layout = state.layoutInfo
            val page = (layout.viewportEndOffset - layout.viewportStartOffset - 16).coerceAtLeast(1)
            state.animateScrollBy(page.toFloat() * direction)
        }
    }
}

@Composable
internal fun PagedColumn(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = rememberScrollState()
    val scope = rememberCoroutineScope()
    Column(modifier) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(state).padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
        if (state.canScrollBackward || state.canScrollForward) {
            PageButtons(state.canScrollBackward, state.canScrollForward) { direction ->
                scope.launch { state.animateScrollBy((state.viewportSize - 16).coerceAtLeast(1).toFloat() * direction) }
            }
        }
    }
}
