package com.gabedev.mangako.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.gabedev.mangako.R
import com.gabedev.mangako.Screen
import com.gabedev.mangako.ui.TestTags

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DynamicTopBar(
    modifier: Modifier = Modifier,
    currentScreen: Screen? = null,
    topBarVisible: Boolean = true,
    alwaysShowSearchBar: Boolean = true,
    placeholderRes: Int = R.string.search_placeholder,
    initialQuery: String = "",
    focusRequest: Int = 0,
    onDebouncedQuery: (String) -> Unit,
    expandedContent: @Composable (() -> Unit)? = null,
) {
    var searchQuery by rememberSaveable { mutableStateOf(initialQuery) }
    var searchBarVisible by rememberSaveable { mutableStateOf(alwaysShowSearchBar) }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    LaunchedEffect(focusRequest) {
        if (focusRequest > 0) searchBarVisible = true
    }

    AnimatedVisibility(visible = topBarVisible, enter = expandVertically(), exit = shrinkVertically()) {
        if (searchBarVisible) {
            AppSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onDebouncedQuery = onDebouncedQuery,
                placeholderRes = placeholderRes,
                modifier = modifier,
                inputModifier = Modifier.testTag(TestTags.ExploreSearch),
                focusRequest = focusRequest,
                onBack = if (alwaysShowSearchBar) null else {
                    {
                        searchQuery = ""
                        onDebouncedQuery("")
                        searchBarVisible = false
                    }
                },
                onClear = { if (!alwaysShowSearchBar) searchBarVisible = false },
                expandedContent = expandedContent,
            )
        } else if (currentScreen != null) {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
                title = { Text(stringResource(currentScreen.titleRes), fontWeight = FontWeight.Bold) },
                navigationIcon = { Icon(currentScreen.icon, stringResource(currentScreen.titleRes)) },
                actions = {
                    IconButton(onClick = { searchBarVisible = true }) {
                        Icon(Icons.Default.Search, stringResource(R.string.cd_search))
                    }
                },
            )
        }
    }
}
