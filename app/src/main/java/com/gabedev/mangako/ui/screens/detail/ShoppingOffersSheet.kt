package com.gabedev.mangako.ui.screens.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gabedev.mangako.R
import com.gabedev.mangako.data.model.ShoppingOffer
import com.gabedev.mangako.data.model.Volume
import com.gabedev.mangako.core.Utils
import com.gabedev.mangako.ui.components.MangaCoverImage
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShoppingOffersSheet(
    state: ShoppingOffersUiState,
    onRetry: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var expandedVolumeIds by rememberSaveable(state.results.map { it.volume.id }) {
        mutableStateOf(emptyList<String>())
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = LocalConfiguration.current.screenHeightDp.dp * 0.85f)
                .testTag("shopping-results"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "heading") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(R.string.shopping_selection_count, state.results.size),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        stringResource(R.string.shopping_provider_mercadolivre),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            state.results.forEach { result ->
                val id = result.volume.id
                item(key = "header-$id") {
                    Text(
                        stringResource(R.string.label_volume_format, volumeLabel(result.volume)),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                item(key = "status-$id") {
                    when {
                        result.isLoading -> Row(
                            Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(Modifier.size(24.dp))
                            Text(stringResource(R.string.shopping_search_loading))
                        }
                        result.error != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(result.error.messageResource()))
                            Button(onClick = { onRetry(id) }, enabled = !state.isLoading) {
                                Text(stringResource(R.string.shopping_retry))
                            }
                        }
                        result.response?.offers.isNullOrEmpty() -> Text(
                            stringResource(R.string.shopping_no_offers),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (result.response?.volumeSpecific == false) {
                                Text(stringResource(R.string.shopping_broad_search), style = MaterialTheme.typography.bodySmall)
                            }
                            result.response?.fetchedAt?.let { timestamp ->
                                Text(
                                    stringResource(R.string.shopping_fetched_at, formatTimestamp(timestamp, LocalConfiguration.current.locales[0])),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                val offers = result.response?.offers.orEmpty()
                val expanded = id in expandedVolumeIds
                items(if (expanded) offers else offers.take(1), key = { "$id-${it.id}" }) { offer ->
                    ShoppingOfferCard(offer)
                }
                if (offers.size > 1) {
                    item(key = "expand-$id") {
                        TextButton(
                            onClick = {
                                expandedVolumeIds = if (expanded) expandedVolumeIds - id else expandedVolumeIds + id
                            },
                            modifier = Modifier.fillMaxWidth().testTag("shopping-expand-$id"),
                        ) {
                            Text(
                                if (expanded) stringResource(R.string.shopping_collapse_offers)
                                else stringResource(R.string.shopping_expand_offers, offers.size - 1),
                            )
                            Icon(
                                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.padding(start = 8.dp).size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun ShoppingOffersError.messageResource(): Int = when (this) {
    ShoppingOffersError.AUTHENTICATION -> R.string.shopping_error_auth
    ShoppingOffersError.NOT_CONFIGURED -> R.string.shopping_error_configuration
    ShoppingOffersError.RATE_LIMITED -> R.string.shopping_error_rate_limit
    ShoppingOffersError.TIMEOUT -> R.string.shopping_error_timeout
    ShoppingOffersError.UNAVAILABLE -> R.string.shopping_error_provider
    ShoppingOffersError.CONNECTION -> R.string.shopping_search_error
    ShoppingOffersError.UNKNOWN -> R.string.shopping_search_error
}

@Composable
private fun ShoppingOfferCard(offer: ShoppingOffer) {
    val uriHandler = LocalUriHandler.current
    val locale = LocalConfiguration.current.locales[0]
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!offer.thumbnail.isNullOrBlank()) {
                MangaCoverImage(
                    imageUrl = offer.thumbnail,
                    contentDescription = null,
                    modifier = Modifier
                        .width(64.dp)
                        .height(88.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = offer.title,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                offer.sellerName?.let { seller ->
                    Text(
                        text = stringResource(R.string.shopping_seller, seller),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatPrice(offer.price, offer.currencyId, locale),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    offer.originalPrice?.let { originalPrice ->
                        Text(
                            text = formatPrice(originalPrice, offer.currencyId, locale),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textDecoration = TextDecoration.LineThrough,
                        )
                    }
                }
                offer.discountPercent?.let { discount ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    ) {
                        Text(
                            text = stringResource(R.string.shopping_discount, discount),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                OutlinedButton(
                    onClick = { uriHandler.openUri(offer.permalink) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.shopping_buy))
                }
            }
        }
    }
}

private fun volumeLabel(volume: Volume): String = Utils.handleVolumeLabel(
    volume.volume,
    volume.locale,
    volume.isSpecialEdition,
)

private fun formatPrice(price: Double, currencyId: String, locale: Locale): String {
    val formatter = NumberFormat.getCurrencyInstance(locale)
    runCatching { Currency.getInstance(currencyId) }.getOrNull()?.let { formatter.currency = it }
    return formatter.format(price)
}

private fun formatTimestamp(timestamp: String, locale: Locale): String = runCatching {
    DateTimeFormatter
        .ofLocalizedDateTime(FormatStyle.SHORT)
        .withLocale(locale)
        .withZone(ZoneId.systemDefault())
        .format(Instant.parse(timestamp))
}.getOrDefault(timestamp)
