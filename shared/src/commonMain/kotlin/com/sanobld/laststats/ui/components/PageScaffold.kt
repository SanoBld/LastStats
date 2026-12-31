package com.sanobld.laststats.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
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
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.tx

/**
 * A full page with the app's top bar: back and the page's buttons in one group on the left, then the title.
 * Every pushed page uses it. [compact] is kept for callers; every bar is now the same.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PageScaffold(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    /** How many buttons [actions] holds: they are glued to the back button in one group. */
    actionCount: Int = 0,
    /** Small bar for pages with tabs right under it (the large bar left a big empty band). */
    compact: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    // One bar on every page, the same as Settings: back (and the page's buttons) on the left, then the title in
    // the theme colour on the same line. The big title under the back button made pages look different.
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = scheme.surface,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        title,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        // A long title gets smaller on a phone before it is ever cut
                        autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 17.sp, maxFontSize = 24.sp),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                        modifier = Modifier.semantics { heading() },
                    )
                },
                navigationIcon = { LeftButtons(onBack, actionCount, actions) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = scheme.surface,
                    scrolledContainerColor = scheme.surfaceContainer,
                    titleContentColor = scheme.primary,
                ),
                expandedHeight = 68.dp,
                scrollBehavior = scrollBehavior,
            )
        },
        content = content,
    )
}

/**
 * Back and the page's own buttons together on the left, 16 dp from the edge like every other page
 * (before, the actions sat alone on the right).
 */
@Composable
private fun LeftButtons(onBack: (() -> Unit)?, actionCount: Int, actions: @Composable RowScope.() -> Unit) {
    // 12 dp before the title, as on the Settings page
    androidx.compose.foundation.layout.Row(
        Modifier.padding(start = 8.dp, end = 12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(3.dp),
    ) {
        if (onBack != null) M3BackButton(onBack, groupSize = actionCount + 1)
        actions()
    }
}

/**
 * A page title that uses the width it has: full size when it fits on one line, a little smaller when that is
 * enough to keep one line, and only then two lines (never below a readable size). The old rule shrank every
 * title over 14 letters, even when it fitted, which left big titles small with half the bar empty.
 */
@Composable
private fun FitTitle(title: String) {
    val base = androidx.compose.material3.LocalTextStyle.current
    androidx.compose.foundation.layout.BoxWithConstraints {
        if (!constraints.hasBoundedWidth || base.fontSize == androidx.compose.ui.unit.TextUnit.Unspecified) {
            Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            return@BoxWithConstraints
        }
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        val width = constraints.maxWidth
        val (style, lines) = androidx.compose.runtime.remember(title, width, base) {
            val full = base.fontSize.value
            val floor = minOf(full, 20f)
            fun styleAt(sz: Float) = base.copy(fontSize = sz.sp, lineHeight = (sz * 1.18f).sp)
            fun fits(sz: Float, lines: Int): Boolean {
                val r = measurer.measure(
                    title, styleAt(sz), maxLines = lines, softWrap = lines > 1,
                    constraints = androidx.compose.ui.unit.Constraints(maxWidth = width),
                )
                return !r.hasVisualOverflow && r.lineCount <= lines
            }
            // One line, from the full size down to 80 % of it
            var sz = full
            while (sz >= full * 0.8f) {
                if (fits(sz, 1)) return@remember styleAt(sz) to 1
                sz -= 1f
            }
            // Two lines, from the full size down to a readable floor
            sz = full
            while (sz >= floor) {
                if (fits(sz, 2)) return@remember styleAt(sz) to 2
                sz -= 1f
            }
            styleAt(floor) to 2
        }
        Text(title, maxLines = lines, overflow = TextOverflow.Ellipsis, style = style, modifier = Modifier.semantics { heading() })
    }
}
