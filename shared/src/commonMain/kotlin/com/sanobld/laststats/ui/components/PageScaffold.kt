package com.sanobld.laststats.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.sanobld.laststats.core.tx

/**
 * A full page with a Material 3 Expressive large flexible top app bar (as Metrolist and Tomato):
 * the big title sits under the back button and shrinks into the bar when the content scrolls.
 * Every pushed page uses it.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PageScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    /** Small bar for pages with tabs right under it (the large bar left a big empty band). */
    compact: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // Nothing: no plain fill, the Nothing OS 5.0 background of the page shows through
    val nothing = com.sanobld.laststats.ui.theme.LocalNothingUi.current
    val fill = if (nothing) androidx.compose.ui.graphics.Color.Transparent else scheme.surface
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = if (compact) modifier else modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = fill,
        topBar = {
            if (compact) {
                TopAppBar(
                    title = {
                        Text(
                            title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.semantics { heading() },
                        )
                    },
                    navigationIcon = {
                        M3BackButton(onBack)
                    },
                    actions = actions,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = fill,
                        scrolledContainerColor = scheme.surfaceContainer,
                        titleContentColor = scheme.onSurface,
                    ),
                )
            } else {
                LargeFlexibleTopAppBar(
                    title = {
                        // Long titles ("Music compatibility", "Achievements" in some languages) were cut:
                        // they take a smaller size and may use two lines
                        val long = title.length > 14
                        Text(
                            title,
                            maxLines = if (long) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                            style = if (long) MaterialTheme.typography.headlineSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                            else androidx.compose.material3.LocalTextStyle.current,
                            modifier = Modifier.semantics { heading() },
                        )
                    },
                    navigationIcon = {
                        M3BackButton(onBack)
                    },
                    actions = actions,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = fill,
                        scrolledContainerColor = scheme.surfaceContainer,
                        titleContentColor = scheme.onSurface,
                    ),
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        content = content,
    )
}
