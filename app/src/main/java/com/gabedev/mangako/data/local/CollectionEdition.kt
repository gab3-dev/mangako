package com.gabedev.mangako.data.local

import com.gabedev.mangako.data.model.Manga
import com.gabedev.mangako.data.model.Volume
import java.math.BigDecimal
import java.util.Locale

object CollectionEdition {
    const val STANDARD = "0"

    fun normalize(edition: String?): String? {
        val cleaned = edition?.trim()?.removePrefix(".")?.takeIf { it.isNotEmpty() } ?: return null
        if (cleaned == STANDARD) return null
        return runCatching { BigDecimal("0.$cleaned") }.getOrNull()
            ?.takeIf { it.compareTo(BigDecimal.ZERO) > 0 }
            ?.stripTrailingZeros()
            ?.toPlainString()
            ?.removePrefix("0.")
    }

    fun editionKey(volume: Float?): String? {
        if (volume == null || !volume.isFinite() || volume < 0f) return null
        val decimal = BigDecimal(volume.toString()).stripTrailingZeros()
        val fraction = decimal.remainder(BigDecimal.ONE).stripTrailingZeros()
        if (fraction.compareTo(BigDecimal.ZERO) == 0) return STANDARD
        return fraction.toPlainString().removePrefix("0.")
    }

    fun availableEditions(volumes: List<Volume>): List<String> {
        val keys = volumes.mapNotNull { editionKey(it.volume) }.toSet()
        return keys.sortedWith(
            compareBy<String> { it != STANDARD }
                .thenBy { runCatching { BigDecimal("0.$it") }.getOrDefault(BigDecimal.ZERO) }
                .thenBy { it }
        )
    }

    fun availableLanguagesByEdition(volumes: List<Volume>): Map<String, List<String>> =
        volumes
            .mapNotNull { volume ->
                val key = editionKey(volume.volume) ?: return@mapNotNull null
                val locale = volume.locale.trim().replace('_', '-').takeIf { it.isNotEmpty() }
                    ?: return@mapNotNull null
                key to locale
            }
            .groupBy(
                keySelector = { it.first },
                valueTransform = { it.second },
            )
            .mapValues { (_, locales) ->
                locales
                    .distinctBy { it.lowercase(Locale.ROOT) }
                    .sortedBy { it.lowercase(Locale.ROOT) }
            }

    fun isEffectiveSpecial(volume: Volume, collectionEdition: String?): Boolean {
        val selected = normalize(collectionEdition) ?: return volume.isSpecialEdition
        return editionKey(volume.volume) != selected
    }

    fun displayVolumeNumber(volume: Volume, collectionEdition: String?): Float? {
        val selected = normalize(collectionEdition) ?: return volume.volume
        val number = volume.volume ?: return null
        if (!number.isFinite() || editionKey(number) != selected) return number
        return BigDecimal(number.toString()).toInt().toFloat()
    }

    fun filterVolumes(
        volumes: List<Volume>,
        coverLanguage: CoverLanguage,
        originalLanguage: String?,
        collectionEdition: String?,
    ): List<Volume> {
        val selected = normalize(collectionEdition)
            ?: return coverLanguage.filterVolumes(volumes, originalLanguage)
        return coverLanguage.filterVolumes(
            volumes = volumes,
            originalLanguage = originalLanguage,
            isSpecial = { isEffectiveSpecial(it, selected) },
        )
    }

    fun effectiveVolumeCount(manga: Manga, volumes: List<Volume>): Int {
        val selected = normalize(manga.collectionEdition) ?: return manga.volumeCount
        val integers = volumes.asSequence()
            .filter { editionKey(it.volume) == selected }
            .mapNotNull { it.baseIntegerVolume() }
            .toList()
        val maxInt = integers.maxOrNull() ?: return 0
        return if (maxInt > 0) maxInt else integers.distinct().size
    }

    fun effectiveOwnedCount(manga: Manga, volumes: List<Volume>, fallbackOwned: Int): Int {
        val selected = normalize(manga.collectionEdition) ?: return fallbackOwned
        return volumes.asSequence()
            .filter { it.owned && editionKey(it.volume) == selected }
            .mapNotNull { it.baseIntegerVolume() }
            .distinct()
            .count()
    }

    fun hasEffectiveSpecialEditions(volumes: List<Volume>, collectionEdition: String?): Boolean =
        volumes.any { isEffectiveSpecial(it, collectionEdition) }

    fun volumeComparator(collectionEdition: String?): Comparator<Volume> =
        compareBy<Volume> { isEffectiveSpecial(it, collectionEdition) }
            .thenBy { displayVolumeNumber(it, collectionEdition) ?: Float.MAX_VALUE }
            .thenBy { it.volume ?: Float.MAX_VALUE }
            .thenBy { it.locale }
            .thenBy { it.id }

    private fun Volume.baseIntegerVolume(): Int? =
        volume?.takeIf { it.isFinite() && it >= 0f }?.let { BigDecimal(it.toString()).toInt() }
}
