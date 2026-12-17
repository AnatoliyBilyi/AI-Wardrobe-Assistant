package com.example.anatolii

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

@Composable
internal fun WardrobeCatalogDialog(
    wardrobe: List<WardrobeItem>,
    onDismiss: () -> Unit,
    onSelect: (ItemDraft) -> Unit
) {
    var group by rememberSaveable { mutableStateOf(CatalogGroup.OUTERWEAR) }
    var query by rememberSaveable { mutableStateOf("") }
    val available = remember(wardrobe, group) {
        WardrobeCatalog.groups.getValue(group).filterNot { draft -> wardrobe.any(draft::matchesCatalogItem) }
    }
    val results = remember(available, query) {
        val search = catalogKey(query)
        available.filter { catalogKey("${it.color} ${it.use}").contains(search) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Каталог одягу") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CatalogGroup.entries.forEach { choice ->
                        FilterChip(
                            selected = group == choice,
                            onClick = {
                                group = choice
                                query = ""
                            },
                            leadingIcon = { Text(choice.icon, Modifier.clearAndSetSemantics { }) },
                            label = { Text(choice.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, label = { Text("Назва, колір або стиль") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                if (results.isEmpty()) {
                    Text(if (available.isEmpty()) "Усі речі цієї категорії вже в гардеробі."
                        else "За цим запитом речей не знайдено.")
                } else {
                    key(group) {
                        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp).weight(1f, fill = false)) {
                            items(results, key = { it.name }) { draft ->
                                ListItem(
                                    headlineContent = { Text(draft.name) },
                                    supportingContent = {
                                        Text("${draft.color} · Теплота: ${draft.warmth.label.lowercase()}")
                                    },
                                    modifier = Modifier.clickable(role = Role.Button) { onSelect(draft) },
                                    colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Закрити") } }
    )
}
