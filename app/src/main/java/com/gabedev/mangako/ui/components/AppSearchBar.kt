package com.gabedev.mangako.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import com.gabedev.mangako.R
import kotlinx.coroutines.delay

/** Shared input and submission behavior; the caller owns the query and places the fixed header. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onDebouncedQuery: (String) -> Unit,
    @StringRes placeholderRes: Int,
    modifier: Modifier = Modifier,
    inputModifier: Modifier = Modifier,
    focusRequest: Int = 0,
    onBack: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    expandedContent: @Composable (() -> Unit)? = null,
) {
    var debouncedQuery by remember { mutableStateOf(query.trim()) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val currentSearch by rememberUpdatedState(onDebouncedQuery)
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    LaunchedEffect(query) {
        delay(600)
        debouncedQuery = query.trim()
    }
    LaunchedEffect(debouncedQuery) { currentSearch(debouncedQuery) }
    LaunchedEffect(focusRequest) {
        if (focusRequest > 0) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    SearchBar(
        modifier = modifier.fillMaxWidth().semantics { traversalIndex = 0f },
        inputField = {
            SearchBarDefaults.InputField(
                query = query,
                onQueryChange = onQueryChange,
                onSearch = {
                    debouncedQuery = query.trim()
                    expanded = false
                    keyboard?.hide()
                    focusManager.clearFocus()
                },
                expanded = expanded,
                onExpandedChange = { expanded = it && expandedContent != null },
                modifier = inputModifier.focusRequester(focusRequester),
                leadingIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cd_back))
                        }
                    } else {
                        Icon(Icons.Default.Search, stringResource(R.string.cd_search_icon))
                    }
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = {
                            onQueryChange("")
                            debouncedQuery = ""
                            onClear?.invoke()
                        }) {
                            Icon(Icons.Default.Close, stringResource(R.string.cd_close_search))
                        }
                    }
                },
                placeholder = { Text(stringResource(placeholderRes)) },
            )
        },
        expanded = expanded,
        onExpandedChange = { expanded = it && expandedContent != null },
    ) {
        expandedContent?.invoke()
    }
}
