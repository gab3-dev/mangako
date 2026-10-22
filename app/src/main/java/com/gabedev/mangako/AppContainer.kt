package com.gabedev.mangako

import android.content.Context
import androidx.room.withTransaction
import com.gabedev.mangako.backup.BackupManager
import com.gabedev.mangako.backup.BackupScheduler
import com.gabedev.mangako.core.FileLogger
import com.gabedev.mangako.core.appTextLocale
import com.gabedev.mangako.core.unavailableMangaTitle
import com.gabedev.mangako.data.local.LocalDatabase
import com.gabedev.mangako.data.local.getCoverLanguage
import kotlinx.coroutines.flow.first
import com.gabedev.mangako.data.local.MangaKoDatabase
import com.gabedev.mangako.data.remote.api.MangaDexAPI
import com.gabedev.mangako.data.remote.api.MangaKoAPI
import com.gabedev.mangako.data.repository.ConfigurableMangaRepository
import com.gabedev.mangako.data.repository.LibraryRepository
import com.gabedev.mangako.data.repository.LibraryRepositoryImpl
import com.gabedev.mangako.data.repository.MangaDexRepository
import com.gabedev.mangako.data.repository.MangaDexRepositoryImpl
import com.gabedev.mangako.data.repository.MangaKoRepositoryImpl
import com.gabedev.mangako.data.repository.MangaKoShoppingRepositoryImpl
import com.gabedev.mangako.data.repository.ShoppingRepository
import com.gabedev.mangako.data.repository.UnavailableShoppingRepository
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

data class AppContainer(
    val database: LocalDatabase,
    val logger: FileLogger,
    val mangaRepository: MangaDexRepository,
    val localRepository: LibraryRepository,
    val shoppingRepository: ShoppingRepository,
    val backupManager: BackupManager? = null,
) {
    companion object {
        fun create(context: Context): AppContainer {
            val database = MangaKoDatabase(context).getDatabase()
            val logger = FileLogger(context)
            val backupManager = BackupManager(context.applicationContext, database)
            val mangaDexApi = Retrofit.Builder()
                .baseUrl("https://api.mangadex.org/")
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(MangaDexAPI::class.java)
            val mangaDexRepository = MangaDexRepositoryImpl(
                mangaDexApi, logger, context::unavailableMangaTitle,
                coverLanguageProvider = { context.getCoverLanguage().first() },
                localeProvider = context::appTextLocale,
            )
            val mangaKoApis = BuildConfig.MANGAKO_API_TOKEN
                .takeIf { it.isNotBlank() }
                ?.let { token ->
                    val client = OkHttpClient.Builder()
                        // Let the catalog fall back to MangaDex promptly when the optional backend is unavailable.
                        .callTimeout(7, TimeUnit.SECONDS)
                        .addInterceptor { chain ->
                            chain.proceed(
                                chain.request().newBuilder()
                                    .header("Authorization", "Bearer $token")
                                    .build(),
                            )
                        }
                        .build()
                    val retrofit = Retrofit.Builder()
                        .baseUrl(BuildConfig.MANGAKO_API_BASE_URL)
                        .client(client)
                        .addConverterFactory(GsonConverterFactory.create())
                        .build()
                    val shoppingClient = client.newBuilder()
                        .callTimeout(45, TimeUnit.SECONDS)
                        .readTimeout(40, TimeUnit.SECONDS)
                        .build()
                    retrofit.create(MangaKoAPI::class.java) to retrofit.newBuilder()
                        .client(shoppingClient)
                        .build()
                        .create(MangaKoAPI::class.java)
                }
            val mangaKoApi = mangaKoApis?.first
            val mangaKoRepository = mangaKoApi?.let { api ->
                MangaKoRepositoryImpl(
                    api, context::unavailableMangaTitle,
                    coverLanguageProvider = { context.getCoverLanguage().first() },
                    localeProvider = context::appTextLocale,
                )
            }

            return AppContainer(
                database = database,
                logger = logger,
                mangaRepository = ConfigurableMangaRepository(
                    context = context.applicationContext,
                    mangaDexRepository = mangaDexRepository,
                    mangaKoRepository = mangaKoRepository,
                ),
                localRepository = LibraryRepositoryImpl(
                    db = database,
                    logger = logger,
                    onBackupRelevantChange = {
                        BackupScheduler.enqueueAfterChange(context.applicationContext)
                    },
                    runInTransaction = { operation ->
                        database.withTransaction { operation() }
                    },
                ),
                shoppingRepository = mangaKoApis?.second?.let { api ->
                    MangaKoShoppingRepositoryImpl(api, onError = { logger.logError(it) })
                }
                    ?: UnavailableShoppingRepository(),
                backupManager = backupManager,
            )
        }
    }
}
