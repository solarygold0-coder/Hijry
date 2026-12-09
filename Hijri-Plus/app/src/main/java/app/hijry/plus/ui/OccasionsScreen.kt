package app.hijry.plus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.hijry.plus.core.OccasionKind
import app.hijry.plus.core.Occasions

@Composable
fun OccasionsScreen(modifier: Modifier) {
    val env = LocalEnv.current
    var kind by rememberSaveable { mutableStateOf<OccasionKind?>(null) }
    val all = remember(env.today) { Occasions.upcoming(env.calendar, env.today) }
    val shown = all.filter { kind == null || it.occasion.kind == kind }

    LazyColumn(modifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = kind == null, onClick = { kind = null }, label = { Text("الكل") })
                OccasionKind.entries.forEach { k ->
                    FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k.label) })
                }
            }
        }
        item {
            Text(
                "المواعيد الدينية حسب تقويم أم القرى، وقد تختلف بيوم حسب إعلان الرؤية.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(shown, key = { it.occasion.id + it.start }) { item ->
            SectionCard(null) { OccasionRow(item, showAbout = true) }
        }
    }
}
