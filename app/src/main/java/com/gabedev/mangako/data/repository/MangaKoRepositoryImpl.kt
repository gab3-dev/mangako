package com.gabedev.mangako.data.repository

import com.gabedev.mangako.core.Utils
import com.gabedev.mangako.data.local.CoverLanguage
import com.gabedev.mangako.data.dto.MangaKoMangaDto
import com.gabedev.mangako.data.dto.MangaKoVolumeDto
import com.gabedev.mangako.data.model.Manga
import com.gabedev.mangako.data.model.Volume
import com.gabedev.mangako.data.remote.api.MangaKoAPI
import java.util.Locale

class MangaKoRepositoryImpl(
    private val api: MangaKoAPI,
    private val unavailableTitle: (Locale) -> String,
    private val coverLanguageProvider: suspend () -> CoverLanguage = { CoverLanguage.JAPANESE },
    private val localeProvider: () -> Locale = { Locale.getDefault() },
) : MangaDexRepository {
    override suspend fun searchManga(title: String, offset: Int?): List<Manga> {
        return searchMangaPage(title, offset, 10)
    }

    override suspend fun searchMangaPage(title: String, offset: Int?, limit: Int): List<Manga> {
        return api.searchMangas(
            title = title.trim().ifBlank { null },
            limit = limit,
            offset = offset ?: 0,
            locale = coverLanguageProvider().apiLocale,
        ).map { it.toManga() }
    }

    override suspend fun enrichManga(manga: Manga): Manga {
        if (manga.volumeCount > 0) return manga
        // Search may have fallen back to MangaDex before switching back to this repository.
        val latestVolumeCount = getManga(manga.id).volumeCount
        return if (latestVolumeCount > 0) manga.copy(volumeCount = latestVolumeCount) else manga
    }

    override suspend fun getManga(id: String, refresh: Boolean): Manga {
        return api.getManga(id, refresh, coverLanguageProvider().apiLocale).toManga()
    }

    override suspend fun getMangaCoverFileName(id: String): String {
        return api.getManga(id).covers.firstOrNull { it.isPrimary }?.sourceUrl.orEmpty()
    }

    override suspend fun getAuthorNameById(id: String): String = ""

    override suspend fun getCoverListByManga(
        manga: Manga,
        offset: Int?,
        limit: Int,
        refresh: Boolean,
    ): List<Volume> {
        return api.getVolumes(
            mangaRef = manga.id,
            limit = limit,
            offset = offset ?: 0,
            refresh = refresh,
            locale = requestedCoverLanguage(manga),
        ).map { it.toVolume(manga) }
    }

    override fun log(message: Exception) = Unit

    private suspend fun requestedCoverLanguage(manga: Manga): String? {
        val language = manga.coverLanguage
            ?.let(CoverLanguage::fromStored)
            ?: coverLanguageProvider()
        return if (manga.coverLanguage != null && language == CoverLanguage.ORIGINAL) {
            manga.originalLanguage
        } else {
            language.apiLocale
        }
    }

    private fun MangaKoMangaDto.toManga(): Manga {
        val locale = localeProvider()
        val titles = localizations.map { it.language to it.title } + aliases.map { it.language to it.title }
        val title = Utils.localizedTitle(titles, locale) ?: unavailableTitle(locale)
        return Manga(
            id = mangaDexId ?: id,
            title = title,
            altTitle = Utils.alternativeTitle(titles),
            coverId = covers.firstOrNull { it.isPrimary }?.mangaDexCoverId
                ?: covers.firstOrNull { it.isPrimary }?.id,
            coverUrl = covers.firstOrNull { it.isPrimary }?.imageUrl
                ?: covers.firstOrNull { it.isPrimary }?.sourceUrl.orEmpty(),
            author = authors.firstOrNull()?.name,
            description = Utils.localizedDescription(
                localizations.sortedByDescending { it.isPrimary }.map { it.language to it.description },
                locale,
            ),
            status = status,
            volumeCount = latestVolumeNumber?.toFloatOrNull()?.toInt() ?: 0,
            originalLanguage = originalLanguage,
        )
    }

    private fun MangaKoVolumeDto.toVolume(manga: Manga): Volume {
        return Volume(
            id = mangaDexCoverId ?: id,
            mangaId = manga.id,
            title = manga.title,
            coverUrl = imageUrl ?: sourceUrl.orEmpty(),
            volume = volume?.toFloatOrNull(),
            locale = locale,
            isSpecialEdition = isSpecialEdition,
            createdAt = sourceCreatedAt,
            updatedAt = sourceUpdatedAt ?: updatedAt,
        )
    }

}
