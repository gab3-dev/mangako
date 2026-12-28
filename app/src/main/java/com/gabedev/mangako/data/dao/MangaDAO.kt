package com.gabedev.mangako.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.gabedev.mangako.data.model.Manga
import com.gabedev.mangako.data.model.MangaWithOwned
import com.gabedev.mangako.data.model.MangaWithVolume

@Dao
interface MangaDAO {
    @Query("SELECT * FROM Manga")
    suspend fun getAllManga(): List<Manga>

    @Query("SELECT * FROM Manga WHERE id = :id")
    suspend fun getMangaById(id: String): Manga?

    @Transaction
    @Query("SELECT * FROM Manga WHERE id = :id")
    suspend fun getMangaWithVolumeById(id: String): MangaWithVolume?

    @Transaction
    @Query("SELECT * FROM Manga WHERE on_user_library = 1 ORDER BY title")
    suspend fun getLibraryMangaWithVolumes(): List<MangaWithVolume>

    // @Query("SELECT * FROM MangaWithOwned WHERE id = :id")
    // suspend fun getMangaWithOwned(id: String): MangaWithOwned?

    @Query("SELECT * FROM MangaWithOwned ORDER BY title")
    fun getAllMangaWithOwned(): List<MangaWithOwned>

    @Query("SELECT * FROM Manga WHERE title LIKE '%' || :title || '%'")
    suspend fun searchMangaByTitle(title: String): List<Manga>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertManga(
        manga: Manga
    ): Long

    @Update
    suspend fun updateManga(
        manga: Manga
    ): Int

    @Update(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateMangaLibraryStatus(
        manga: Manga
    ): Int

    @Query("UPDATE Manga SET cover_language = :coverLanguage WHERE id = :id")
    suspend fun updateCoverLanguage(id: String, coverLanguage: String?): Int

    @Query("UPDATE Manga SET collection_edition = :collectionEdition WHERE id = :id")
    suspend fun updateCollectionEdition(id: String, collectionEdition: String?): Int

    @Query("DELETE FROM Manga WHERE id = :id")
    suspend fun deleteMangaById(id: String): Int

    @Query("UPDATE Manga SET on_user_library = 0 WHERE on_user_library = 1")
    suspend fun clearLibraryStatus()

    @Delete
    suspend fun deleteManga(
        manga: Manga
    ): Int
}
