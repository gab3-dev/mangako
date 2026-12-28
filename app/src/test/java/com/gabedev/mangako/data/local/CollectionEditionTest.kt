package com.gabedev.mangako.data.local

import com.gabedev.mangako.data.model.Manga
import com.gabedev.mangako.data.model.Volume
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class CollectionEditionTest {
    private fun manga(edition: String? = null, volumeCount: Int = 10) = Manga(
        id = "m1",
        title = "Example",
        coverUrl = "",
        description = "",
        volumeCount = volumeCount,
        originalLanguage = "ja",
        collectionEdition = edition,
    )

    private fun volume(
        id: String,
        number: Float?,
        locale: String = "ja",
        owned: Boolean = false,
        special: Boolean = number?.let { it % 1f != 0f } ?: true,
    ) = Volume(
        id = id,
        mangaId = "m1",
        title = "Example",
        coverUrl = "",
        volume = number,
        locale = locale,
        owned = owned,
        isSpecialEdition = special,
    )

    @Test
    fun `normalize handles standard, prefixed, trailing zeros and invalid values`() {
        assertNull(CollectionEdition.normalize(null))
        assertNull(CollectionEdition.normalize(""))
        assertNull(CollectionEdition.normalize("0"))
        assertNull(CollectionEdition.normalize(".0"))
        assertNull(CollectionEdition.normalize("abc"))
        assertEquals("1", CollectionEdition.normalize("1"))
        assertEquals("1", CollectionEdition.normalize(".1"))
        assertEquals("1", CollectionEdition.normalize("10"))
        assertEquals("05", CollectionEdition.normalize("05"))
        assertEquals("25", CollectionEdition.normalize(".25"))
    }

    @Test
    fun `editionKey extracts exact fractional parts`() {
        assertNull(CollectionEdition.editionKey(null))
        assertNull(CollectionEdition.editionKey(Float.NaN))
        assertNull(CollectionEdition.editionKey(-1.5f))
        assertEquals("0", CollectionEdition.editionKey(1f))
        assertEquals("0", CollectionEdition.editionKey(10f))
        assertEquals("1", CollectionEdition.editionKey(1.1f))
        assertEquals("1", CollectionEdition.editionKey(2.1f))
        assertEquals("5", CollectionEdition.editionKey(1.5f))
        assertEquals("5", CollectionEdition.editionKey(0.5f))
        assertEquals("25", CollectionEdition.editionKey(1.25f))
        assertEquals("05", CollectionEdition.editionKey(2.05f))
    }

    @Test
    fun `availableEditions puts standard first and sorts decimals numerically`() {
        val volumes = listOf(
            volume("v1", 1.5f),
            volume("v2", 1.15f),
            volume("v3", 1f),
            volume("v4", 1.2f),
            volume("v5", null),
            volume("v6", 2.2f),
        )
        assertEquals(listOf("0", "15", "2", "5"), CollectionEdition.availableEditions(volumes))
    }

    @Test
    fun `availableLanguagesByEdition groups distinct sorted locales per edition`() {
        val volumes = listOf(
            volume("v1", 1f, locale = "ja"),
            volume("v2", 2f, locale = "JA"),
            volume("v3", 1f, locale = "pt_br"),
            volume("v4", 1.1f, locale = "pt-br"),
            volume("v5", 2.1f, locale = "en"),
            volume("v6", null, locale = "fr"),
        )
        val result = CollectionEdition.availableLanguagesByEdition(volumes)
        assertEquals(listOf("ja", "pt-br"), result["0"])
        assertEquals(listOf("en", "pt-br"), result["1"])
        assertNull(result["2"])
    }

    @Test
    fun `selected decimal edition becomes regular while others become special`() {
        val std = volume("std", 1f, special = false)
        val ed1Ja = volume("ed1-ja", 1.1f, locale = "ja", special = true)
        val ed1En = volume("ed1-en", 2.1f, locale = "en", special = true)
        val ed2 = volume("ed2", 1.2f, special = true)
        val unnumbered = volume("null", null, special = true)

        assertFalse(CollectionEdition.isEffectiveSpecial(std, null))
        assertTrue(CollectionEdition.isEffectiveSpecial(ed1Ja, null))

        assertTrue(CollectionEdition.isEffectiveSpecial(std, "1"))
        assertFalse(CollectionEdition.isEffectiveSpecial(ed1Ja, "1"))
        assertFalse(CollectionEdition.isEffectiveSpecial(ed1En, "1"))
        assertTrue(CollectionEdition.isEffectiveSpecial(ed2, "1"))
        assertTrue(CollectionEdition.isEffectiveSpecial(unnumbered, "1"))
    }

    @Test
    fun `displayVolumeNumber shows integer only for selected decimal edition`() {
        val std = volume("std", 1f)
        val ed1 = volume("ed1", 1.1f)
        val ed12 = volume("ed12", 12.5f)
        val zeroFive = volume("zero5", 0.5f)
        val ed2 = volume("ed2", 1.2f)

        assertEquals(1.1f, CollectionEdition.displayVolumeNumber(ed1, null))
        assertEquals(1f, CollectionEdition.displayVolumeNumber(ed1, "1"))
        assertEquals(1f, CollectionEdition.displayVolumeNumber(std, "1"))
        assertEquals(1.2f, CollectionEdition.displayVolumeNumber(ed2, "1"))
        assertEquals(12f, CollectionEdition.displayVolumeNumber(ed12, "5"))
        assertEquals(0f, CollectionEdition.displayVolumeNumber(zeroFive, "5"))
    }

    @Test
    fun `filterVolumes applies cover language to selected decimal edition and preserves other editions`() {
        val stdJa = volume("std-ja", 1f, locale = "ja")
        val stdPt = volume("std-pt", 1f, locale = "pt-br")
        val ed1Ja = volume("ed1-ja", 1.1f, locale = "ja")
        val ed1Pt = volume("ed1-pt", 2.1f, locale = "pt-br")
        val all = listOf(stdJa, stdPt, ed1Ja, ed1Pt)

        assertEquals(
            listOf(stdPt, ed1Ja, ed1Pt),
            CollectionEdition.filterVolumes(all, CoverLanguage.PORTUGUESE, "ja", null),
        )
        assertEquals(
            listOf(stdJa, stdPt, ed1Pt),
            CollectionEdition.filterVolumes(all, CoverLanguage.PORTUGUESE, "ja", "1"),
        )
        assertEquals(
            listOf(stdJa, stdPt, ed1Ja),
            CollectionEdition.filterVolumes(all, CoverLanguage.JAPANESE, "ja", "1"),
        )
    }

    @Test
    fun `filterVolumes falls back to original language for Japanese default on decimal editions`() {
        val ed1Ko = volume("ed1-ko", 1.1f, locale = "ko")
        val ed1En = volume("ed1-en", 1.1f, locale = "en")
        val stdJa = volume("std-ja", 1f, locale = "ja")
        val all = listOf(ed1Ko, ed1En, stdJa)

        assertEquals(
            listOf(ed1Ko, stdJa),
            CollectionEdition.filterVolumes(all, CoverLanguage.JAPANESE, "ko", "1"),
        )
    }

    @Test
    fun `effective counts reflect only the selected decimal edition with distinct integers`() {
        val m = manga(edition = "1", volumeCount = 40)
        val volumes = listOf(
            volume("std1", 1f, owned = true),
            volume("std2", 2f, owned = true),
            volume("ed1-1-ja", 1.1f, locale = "ja", owned = true),
            volume("ed1-1-en", 1.1f, locale = "en", owned = true),
            volume("ed1-2", 2.1f, owned = false),
            volume("ed1-5", 5.1f, owned = true),
        )

        assertEquals(5, CollectionEdition.effectiveVolumeCount(m, volumes))
        assertEquals(2, CollectionEdition.effectiveOwnedCount(m, volumes, fallbackOwned = 5))
        assertTrue(CollectionEdition.hasEffectiveSpecialEditions(volumes, "1"))
    }
}
