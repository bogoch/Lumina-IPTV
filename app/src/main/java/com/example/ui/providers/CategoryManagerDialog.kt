package com.example.ui.providers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.components.LuminaFilterPill
import com.example.ui.components.rememberTvInitialFocus
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonText
import com.example.ui.theme.ObsidianGlassBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianCanvas
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.ElectricSapphire
import com.example.ui.theme.SlateMutedText

private enum class CategoryFilterTab(val label: String) {
    ALL("הכל"),
    PINNED("מוצמדות"),
    HIDDEN("מוסתרות")
}

@Composable
fun CategoryManagerDialog(
    allCategories: List<String>,
    pinnedCategories: List<String>,
    hiddenCategories: Set<String>,
    onTogglePin: (String) -> Unit,
    onToggleHide: (String) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(CategoryFilterTab.ALL) }

    val pinnedSet = remember(pinnedCategories) { pinnedCategories.toSet() }
    val hiddenSet = hiddenCategories

    val visibleList = remember(allCategories, pinnedSet, hiddenSet, query, activeTab) {
        val q = query.trim().lowercase()
        allCategories
            .filter { cat ->
                val matchesTab = when (activeTab) {
                    CategoryFilterTab.ALL -> true
                    CategoryFilterTab.PINNED -> cat in pinnedSet
                    CategoryFilterTab.HIDDEN -> cat in hiddenSet
                }
                val matchesQuery = q.isEmpty() || cat.lowercase().contains(q)
                matchesTab && matchesQuery
            }
            .sortedWith(
                compareBy<String>(
                    { if (it in pinnedSet) 0 else if (it in hiddenSet) 2 else 1 },
                    { pinnedCategories.indexOf(it).let { idx -> if (idx == -1) Int.MAX_VALUE else idx } },
                    { it.lowercase() }
                )
            )
    }

    // TV: the remote starts on the first category (not on the search box, which opens a keyboard).
    val firstCategory = visibleList.firstOrNull()
    val initialFocus = rememberTvInitialFocus(firstCategory != null)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .then(initialFocus.container)
                .fillMaxWidth(0.94f)
                .widthIn(max = 580.dp)
                .fillMaxHeight(0.84f)
                .clip(RoundedCornerShape(28.dp))
                .background(ObsidianCanvas)
                .border(1.dp, ObsidianGlassBorder, RoundedCornerShape(28.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ניהול קטגוריות",
                        style = MaterialTheme.typography.titleLarge,
                        color = PlatinumText
                    )
                    Text(
                        text = "${pinnedCategories.size} מוצמדות לראש • ${hiddenCategories.size} מוסתרות (מסונכרן בענן)",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMutedText
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("category_manager_close")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "סגור", tint = PlatinumText)
                }
            }

            // Search
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("חפש קטגוריה או מדינה...", color = SlateMutedText) },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = SlateMutedText)
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "נקה חיפוש", tint = SlateMutedText)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricSapphire,
                    unfocusedBorderColor = ObsidianGlassBorder,
                    focusedContainerColor = ObsidianSurface,
                    unfocusedContainerColor = ObsidianSurface,
                    focusedTextColor = PlatinumText,
                    unfocusedTextColor = PlatinumText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("category_manager_search")
            )

            // Filter Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryFilterTab.entries.forEach { tab ->
                    val count = when (tab) {
                        CategoryFilterTab.ALL -> allCategories.size
                        CategoryFilterTab.PINNED -> pinnedCategories.size
                        CategoryFilterTab.HIDDEN -> hiddenCategories.size
                    }
                    LuminaFilterPill(
                        label = "${tab.label} ($count)",
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        testTag = "cat_mgr_tab_${tab.name.lowercase()}"
                    )
                }
            }

            // Category List
            if (visibleList.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (allCategories.isEmpty()) {
                            "אין קטגוריות טעונות עדיין. רענן את הקטלוג בהגדרות."
                        } else {
                            "לא נמצאו קטגוריות תואמות."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMutedText
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(visibleList, key = { "cat_mgr_$it" }) { cat ->
                        val isPinned = cat in pinnedSet
                        val isHidden = cat in hiddenSet
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isPinned) ElectricSapphire.copy(alpha = 0.14f)
                                    else if (isHidden) ObsidianSurface.copy(alpha = 0.5f)
                                    else ObsidianSurfaceElevated
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isPinned) ElectricSapphire.copy(alpha = 0.5f) else ObsidianGlassBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = when {
                                        isHidden -> SlateMutedText
                                        isPinned -> CinemaGold
                                        else -> PlatinumText
                                    },
                                    textDecoration = if (isHidden) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isPinned || isHidden) {
                                    Text(
                                        text = if (isPinned) "מוצמדת לראש הרשימה" else "מוסתרת מהאפליקציה",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isPinned) ElectricSapphire else LiveCrimsonText
                                    )
                                }
                            }

                            IconButton(
                                onClick = { onTogglePin(cat) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("cat_pin_${cat.hashCode()}")
                                    .then(if (cat == firstCategory) Modifier.focusRequester(initialFocus.requester) else Modifier)
                            ) {
                                Icon(
                                    imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = if (isPinned) "בטל הצמדה" else "הצמד לראש",
                                    tint = if (isPinned) CinemaGold else SlateMutedText
                                )
                            }

                            IconButton(
                                onClick = { onToggleHide(cat) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("cat_hide_${cat.hashCode()}")
                            ) {
                                Icon(
                                    imageVector = if (isHidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (isHidden) "הצג קטגוריה" else "הסתר קטגוריה",
                                    tint = if (isHidden) LiveCrimson else PlatinumText
                                )
                            }
                        }
                    }
                }
            }

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (pinnedCategories.isNotEmpty() || hiddenCategories.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onResetAll,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("category_manager_reset")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("אפס הכל")
                    }
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("category_manager_done")
                        .then(if (firstCategory == null) Modifier.focusRequester(initialFocus.requester) else Modifier)
                ) {
                    Text("סיום")
                }
            }
        }
    }
}
