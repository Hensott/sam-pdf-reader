package com.kir3e.pdfreader.ui.library.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kir3e.pdfreader.R
import com.kir3e.pdfreader.domain.model.Folder
import com.kir3e.pdfreader.ui.library.FolderFilter
import com.kir3e.pdfreader.ui.library.LibraryFolderUi

@Composable
fun FolderChipsRow(
    folders: List<LibraryFolderUi>,
    totalBooksCount: Int,
    uncategorizedCount: Int,
    selectedFilter: FolderFilter,
    onSelectFilter: (FolderFilter) -> Unit,
    onCreateFolderClick: () -> Unit,
    onRenameFolderClick: (Folder) -> Unit,
    onDeleteFolderClick: (Folder) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "filter_all") {
            FolderChip(
                label = "${stringResource(R.string.folder_all)} ($totalBooksCount)",
                selected = selectedFilter is FolderFilter.All,
                onClick = { onSelectFilter(FolderFilter.All) },
                modifier = Modifier.animateItem()
            )
        }

        item(key = "filter_uncategorized") {
            FolderChip(
                label = "${stringResource(R.string.folder_uncategorized)} ($uncategorizedCount)",
                selected = selectedFilter is FolderFilter.Uncategorized,
                onClick = { onSelectFilter(FolderFilter.Uncategorized) },
                modifier = Modifier.animateItem()
            )
        }

        items(
            items = folders,
            key = { "folder_${it.folder.id}" }
        ) { item ->
            var menuExpanded by remember { mutableStateOf(false) }

            Box(modifier = Modifier.animateItem()) {
                FolderChip(
                    label = "${item.folder.name} (${item.bookCount})",
                    selected = selectedFilter is FolderFilter.ByFolder &&
                        selectedFilter.folderId == item.folder.id,
                    showFolderIcon = true,
                    onClick = { onSelectFilter(FolderFilter.ByFolder(item.folder.id)) },
                    onLongClick = { menuExpanded = true }
                )

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_rename)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRenameFolderClick(item.folder)
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDeleteFolderClick(item.folder)
                        }
                    )
                }
            }
        }

        item(key = "add_folder") {
            FolderChip(
                label = stringResource(R.string.folder_add),
                selected = false,
                isActionChip = true,
                onClick = onCreateFolderClick,
                modifier = Modifier.animateItem()
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showFolderIcon: Boolean = false,
    isActionChip: Boolean = false,
    onLongClick: (() -> Unit)? = null
) {
    val containerColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.primary
            isActionChip -> MaterialTheme.colorScheme.surfaceVariant
            else -> MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(220),
        label = "chip_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            selected -> MaterialTheme.colorScheme.onPrimary
            isActionChip -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(220),
        label = "chip_fg"
    )
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary
        isActionChip -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
        else -> MaterialTheme.colorScheme.outline
    }

    val shape = RoundedCornerShape(10.dp)
    Surface(
        modifier = modifier
            .height(34.dp)
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showFolderIcon) {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected || isActionChip) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
