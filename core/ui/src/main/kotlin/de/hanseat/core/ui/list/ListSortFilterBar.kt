package de.hanseat.core.ui.list

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** One choice in a list's sort dropdown — [key] is what gets persisted, [label] what's shown. */
data class SortOption(val key: String, val label: String)

/**
 * §2.9: a reusable search field + sort-field chips + ascending/descending toggle, shared across
 * every list screen so each one only has to supply its own [SortOption]s and wire the callbacks
 * to a persisted [de.hanseat.core.model.ListPreference] via a `ListPreferenceRepository`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListSortFilterBar(
    filterText: String,
    onFilterTextChange: (String) -> Unit,
    sortOptions: List<SortOption>,
    selectedSortKey: String,
    onSortKeySelected: (String) -> Unit,
    sortAscending: Boolean,
    onToggleSortDirection: () -> Unit,
    modifier: Modifier = Modifier,
    filterLabel: String = "Suchen",
) {
    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = filterText,
            onValueChange = onFilterTextChange,
            label = { Text(filterLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            sortOptions.forEach { option ->
                FilterChip(
                    selected = selectedSortKey == option.key,
                    onClick = { onSortKeySelected(option.key) },
                    label = { Text(option.label, maxLines = 1) },
                )
            }
            TextButton(onClick = onToggleSortDirection) {
                Text(if (sortAscending) "↑" else "↓")
            }
        }
    }
}
