package com.lu4p.fokuslauncher.ui.widgets

import android.widget.ImageView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.lu4p.fokuslauncher.R
import com.lu4p.fokuslauncher.data.widget.WidgetProviderInfo
import com.lu4p.fokuslauncher.ui.components.FokusBottomSheet
import com.lu4p.fokuslauncher.ui.util.pressScaleCombinedClickable
import com.lu4p.fokuslauncher.utils.containsNormalizedSearch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetProviderPickerDialog(
        providers: List<WidgetProviderInfo>,
        onSelect: (WidgetProviderInfo) -> Unit,
        onDismiss: () -> Unit,
) {
    var filter by remember { mutableStateOf("") }
    val filtered =
            remember(filter, providers) {
                if (filter.isBlank()) providers
                else {
                    providers.filter {
                        it.label.containsNormalizedSearch(filter) ||
                                it.appLabel.containsNormalizedSearch(filter)
                    }
                }
            }
    val grouped =
            remember(filtered) {
                filtered.groupBy { it.appLabel }
            }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    FokusBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
    ) {
        Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        ) {
            Text(
                    text = stringResource(R.string.widget_picker_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(12.dp))

            // Flat matte search bar
            Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
            ) {
                Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp),
                ) {
                    Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (filter.isEmpty()) {
                            Text(
                                    text = stringResource(R.string.search),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
                            )
                        }
                        BasicTextField(
                                value = filter,
                                onValueChange = { filter = it },
                                singleLine = true,
                                textStyle =
                                        MaterialTheme.typography.bodyMedium.copy(
                                                color = MaterialTheme.colorScheme.onBackground,
                                        ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (filter.isNotEmpty()) {
                        IconButton(
                                onClick = { filter = "" },
                                modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.action_clear),
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxWidth().height(200.dp),
                ) {
                    Text(
                            text = stringResource(R.string.no_widgets),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary,
                    )
                }
            } else {
                LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier.fillMaxWidth().height(460.dp),
                ) {
                    grouped.forEach { (appLabel, appProviders) ->
                        val appIcon = appProviders.firstOrNull { it.appIcon != null }?.appIcon
                        item(
                                key = "hdr_$appLabel",
                                span = { GridItemSpan(2) },
                        ) {
                            Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
                            ) {
                                if (appIcon != null) {
                                    AndroidView(
                                            factory = { context ->
                                                ImageView(context).apply {
                                                    scaleType = ImageView.ScaleType.FIT_CENTER
                                                    setImageDrawable(appIcon)
                                                }
                                            },
                                            update = { it.setImageDrawable(appIcon) },
                                            modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(
                                        text = appLabel,
                                        style =
                                                MaterialTheme.typography.labelLarge.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                ),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        items(appProviders, key = { it.stableKey }) { provider ->
                            WidgetProviderTile(
                                    provider = provider,
                                    onClick = { onSelect(provider) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetProviderTile(
        provider: WidgetProviderInfo,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
) {
    Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier =
                    modifier.fillMaxWidth()
                            .pressScaleCombinedClickable(
                                    pressedScale = 0.96f,
                                    onClick = onClick,
                            ),
    ) {
        Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(10.dp),
        ) {
            Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                            Modifier.fillMaxWidth()
                                    .height(92.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            ) {
                if (provider.preview != null) {
                    AndroidView(
                            factory = { context ->
                                ImageView(context).apply {
                                    adjustViewBounds = true
                                    scaleType = ImageView.ScaleType.FIT_CENTER
                                    setImageDrawable(provider.preview)
                                }
                            },
                            update = { it.setImageDrawable(provider.preview) },
                            modifier = Modifier.fillMaxWidth().height(84.dp).padding(6.dp),
                    )
                } else if (provider.appIcon != null) {
                    AndroidView(
                            factory = { context ->
                                ImageView(context).apply {
                                    scaleType = ImageView.ScaleType.FIT_CENTER
                                    setImageDrawable(provider.appIcon)
                                }
                            },
                            update = { it.setImageDrawable(provider.appIcon) },
                            modifier = Modifier.size(44.dp),
                    )
                } else {
                    Text(
                            text = provider.appLabel.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                    text = provider.label,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(2.dp))
            Text(
                    text = stringResource(R.string.widget_initial_height, provider.defaultHeightDp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
