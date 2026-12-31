package com.example.ui.screens.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BookItem
import com.example.data.BookPermissions
import com.example.data.CategoryItem
import com.example.data.DEFAULT_LIBRARY_CATEGORIES
import com.example.data.ReadingState
import com.example.data.SavedItem
import com.example.ui.components.EdAsyncImage
import com.example.ui.components.EdBadge
import com.example.ui.components.EdEmptyState

@Composable
fun LibraryScreen(
    books: List<BookItem>,
    categories: List<CategoryItem>,
    savedItems: List<SavedItem>,
    readingStates: Map<String, ReadingState>,
    initialCategory: String?,
    canRead: (BookItem) -> Boolean,
    canDownload: (BookItem) -> Boolean,
    onOpenReader: (BookItem) -> Unit,
    onToggleSave: (BookItem) -> Unit,
) {
    val allCategories = remember(categories) {
        val dynamic = categories.filter { it.scope == "library" || it.scope == "both" }.map { it.name }
        listOf("All") + (if (dynamic.isNotEmpty()) dynamic else DEFAULT_LIBRARY_CATEGORIES)
    }

    var selectedCategory by remember(initialCategory) {
        mutableStateOf(initialCategory?.takeIf { it.isNotBlank() } ?: "All")
    }
    var search by remember { mutableStateOf("") }
    var detailBook by remember { mutableStateOf<BookItem?>(null) }

    val savedIds = remember(savedItems) {
        savedItems.filter { it.itemType == "book" }.map { it.refId }.toSet()
    }

    val filtered = remember(books, selectedCategory, search) {
        books.filter { book ->
            (selectedCategory == "All" || book.category.equals(selectedCategory, ignoreCase = true)) &&
                (search.isBlank() || book.title.contains(search, true) || book.author.contains(search, true))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = "Digital Library",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search books or authors...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(allCategories) { cat ->
                FilterChip(
                    selected = selectedCategory.equals(cat, true),
                    onClick = { selectedCategory = cat },
                    label = { Text(cat) },
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (filtered.isEmpty()) {
            EdEmptyState(
                title = "No books in this category",
                description = "Books uploaded via the Admin Dashboard PDF Library manager will appear here live.",
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(filtered, key = { it.id }) { book ->
                    val readable = canRead(book)
                    val state = readingStates[book.id]
                    val saved = book.id in savedIds

                    Surface(
                        onClick = { detailBook = book },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            EdAsyncImage(
                                imageUrl = book.coverUrl,
                                fallbackRes = R.drawable.img_library_books,
                                contentDescription = book.title,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .width(74.dp)
                                    .height(100.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(book.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                                Text(book.author, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    EdBadge(BookPermissions.label(book.permission))
                                    if (!readable) {
                                        Icon(Icons.Rounded.Lock, contentDescription = "Restricted", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                    }
                                }
                                if (state != null) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Last read: page ${state.lastPage} / ${state.totalPages}${if (state.bookmarked) " · Bookmarked" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            IconButton(onClick = { onToggleSave(book) }) {
                                Icon(
                                    imageVector = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = if (saved) "Remove bookmark" else "Save book",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    detailBook?.let { book ->
        val readable = canRead(book)
        val downloadable = canDownload(book)
        AlertDialog(
            onDismissRequest = { detailBook = null },
            title = { Text(book.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EdAsyncImage(
                        imageUrl = book.coverUrl,
                        fallbackRes = R.drawable.img_library_books,
                        contentDescription = book.title,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                    )
                    Text("Author: ${book.author}", style = MaterialTheme.typography.titleSmall)
                    Text("Category: ${book.category}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EdBadge(BookPermissions.label(book.permission))
                        if (downloadable) EdBadge("Download Allowed")
                    }
                    if (book.description.isNotBlank()) {
                        Text(book.description, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (!readable) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                        ) {
                            Text(
                                text = "Access Restricted: Requires ${BookPermissions.label(book.permission)} permission.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { detailBook = null }) { Text("Close") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        detailBook = null
                        onOpenReader(book)
                    },
                    enabled = readable,
                ) {
                    Icon(Icons.Rounded.MenuBook, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open Reader")
                }
            },
        )
    }
}
