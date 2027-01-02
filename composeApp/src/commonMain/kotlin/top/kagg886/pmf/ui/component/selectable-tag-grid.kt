package top.kagg886.pmf.ui.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import top.kagg886.pmf.backend.EnjoyerConfig
import top.kagg886.pmf.util.SearchWords

/**
 * Tags in a table with visible lines. Tap or hold a tag to select it (it turns the selected-tag color); the round
 * button below searches every selected tag together. Colors and sizes come from Settings > EnjoyerPXV.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SelectableTagGrid(
    tags: List<String>,
    selected: SnapshotStateList<String>,
    onSearch: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 3,
) {
    val line = MaterialTheme.colorScheme.outline
    val selectedColor = Color(EnjoyerConfig.tagSelectedColor.toInt())
    val searchColor = Color(EnjoyerConfig.tagSearchButtonColor.toInt())
    Column(modifier) {
        Column(Modifier.fillMaxWidth().border(1.dp, line)) {
            tags.chunked(columns).forEachIndexed { rowIndex, row ->
                if (rowIndex > 0) HorizontalDivider(color = line)
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    for (c in 0 until columns) {
                        if (c > 0) VerticalDivider(color = line)
                        val tag = row.getOrNull(c)
                        val isSelected = tag != null && tag in selected
                        val toggle = {
                            if (tag != null) {
                                if (isSelected) selected.remove(tag) else selected.add(tag)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .background(if (isSelected) selectedColor else Color.Transparent)
                                .combinedClickable(enabled = tag != null, onClick = toggle, onLongClick = toggle)
                                .padding(8.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (tag != null) {
                                Text(
                                    tag,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) Color.Black else Color.Unspecified,
                                )
                            }
                        }
                    }
                }
            }
        }
        val any = selected.isNotEmpty()
        TagMatchChoice(selected)
        Button(
            onClick = { onSearch(searchFor(selected)) },
            enabled = any,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = searchColor, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(EnjoyerConfig.tagSearchButtonHeight.dp),
        ) {
            Text(if (any) "Search by tag(s) (${selected.size})" else "Search by tag(s)")
        }
    }
}

// Kept in memory so the buttons change right away; the setting remembers it.
private var anyTag by mutableStateOf(EnjoyerConfig.tagSearchAny)

/** The search for the selected tags: posts with all of them or with any of them, as chosen in [TagMatchChoice]. */
fun searchFor(selected: List<String>): List<String> = if (anyTag && selected.size > 1) SearchWords.anyOf(selected) else selected.toList()

/** With more than one tag selected: should posts have all of them, or is any of them enough? */
@Composable
fun TagMatchChoice(selected: List<String>) {
    if (selected.size < 2) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
        for ((any, label) in listOf(false to "All of them", true to "Any of them")) {
            FilterChip(
                selected = anyTag == any,
                onClick = {
                    anyTag = any
                    EnjoyerConfig.tagSearchAny = any
                },
                label = { Text(label) },
            )
        }
    }
}
