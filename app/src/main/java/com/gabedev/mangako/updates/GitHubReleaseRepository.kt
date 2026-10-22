package com.gabedev.mangako.updates

import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Headers
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

internal interface GitHubReleasesApi {
    @Headers("Accept: application/vnd.github+json", "X-GitHub-Api-Version: 2022-11-28")
    @GET("repos/gab3-dev/mangako/releases/latest")
    suspend fun latestRelease(): GitHubReleaseDto
}

internal data class GitHubReleaseDto(
    @SerializedName("tag_name") val tag: String?,
    val name: String?,
    val body: String?,
    @SerializedName("html_url") val pageUrl: String?,
    val draft: Boolean,
    val prerelease: Boolean,
    val assets: List<GitHubAssetDto>?,
) {
    fun toRelease(): AppRelease {
        val version = tag ?: throw AppUpdateException(UpdateError.INVALID_RELEASE)
        if (draft || prerelease || AppVersion.parse(version) == null) throw AppUpdateException(UpdateError.INVALID_RELEASE)
        val asset = assets.orEmpty().singleOrNull { it.name == "MangaKo-$version.apk" }
            ?: throw AppUpdateException(UpdateError.INVALID_RELEASE)
        if (!isOfficialApkUrl(asset.url) || asset.size !in 1..MAX_APK_BYTES ||
            pageUrl != "https://github.com/gab3-dev/mangako/releases/tag/$version") {
            throw AppUpdateException(UpdateError.INVALID_RELEASE)
        }
        val digest = asset.digest?.let {
            if (!it.matches(Regex("sha256:[a-fA-F0-9]{64}"))) throw AppUpdateException(UpdateError.INVALID_RELEASE)
            it.substringAfter(':').lowercase()
        }
        return AppRelease(version, name?.takeIf { it.isNotBlank() } ?: version, body.orEmpty().take(60_000), pageUrl, asset.url!!, asset.size, digest)
    }
}

internal data class GitHubAssetDto(
    val name: String?,
    @SerializedName("browser_download_url") val url: String?,
    val size: Long,
    val digest: String?,
)

internal const val MAX_APK_BYTES = 100L * 1024 * 1024

internal fun isOfficialApkUrl(value: String?): Boolean = runCatching {
    val uri = java.net.URI(value ?: return false)
    uri.scheme == "https" && uri.host == "github.com" && uri.userInfo == null &&
        uri.path.startsWith("/gab3-dev/mangako/releases/download/") && uri.path.endsWith(".apk")
}.getOrDefault(false)

class GitHubReleaseRepository internal constructor(
    private val api: GitHubReleasesApi,
    private val client: OkHttpClient,
) {
    constructor() : this(defaultApi(), defaultClient())

    suspend fun latest(): AppRelease = api.latestRelease().toRelease()

    suspend fun download(release: AppRelease, destination: File, onProgress: suspend (Int) -> Unit) = withContext(Dispatchers.IO) {
        if (!isOfficialApkUrl(release.apkUrl) || release.apkSize !in 1..MAX_APK_BYTES) {
            throw AppUpdateException(UpdateError.INVALID_RELEASE)
        }
        destination.parentFile?.mkdirs()
        val temporary = File(destination.parentFile, "${destination.name}.part")
        try {
            client.newCall(Request.Builder().url(release.apkUrl).build()).execute().use { response ->
                if (!response.isSuccessful || !response.request.url.isHttps || response.request.url.host !in setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")) {
                    throw AppUpdateException(UpdateError.DOWNLOAD)
                }
                val body = response.body ?: throw AppUpdateException(UpdateError.DOWNLOAD)
                val digest = MessageDigest.getInstance("SHA-256")
                var bytesRead = 0L
                var lastProgress = -1
                body.byteStream().use { input ->
                    temporary.outputStream().use { output ->
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            kotlinx.coroutines.currentCoroutineContext().ensureActive()
                            val count = input.read(buffer)
                            if (count == -1) break
                            bytesRead += count
                            if (bytesRead > release.apkSize || bytesRead > MAX_APK_BYTES) throw AppUpdateException(UpdateError.INVALID_APK)
                            digest.update(buffer, 0, count)
                            output.write(buffer, 0, count)
                            val progress = (bytesRead * 100 / release.apkSize).toInt()
                            if (progress / 5 != lastProgress / 5 || lastProgress == -1) {
                                onProgress(progress)
                                lastProgress = progress
                            }
                        }
                    }
                }
                val actualDigest = digest.digest().joinToString("") { "%02x".format(it) }
                if (bytesRead != release.apkSize || (release.sha256 != null && actualDigest != release.sha256)) {
                    throw AppUpdateException(UpdateError.INVALID_APK)
                }
            }
            if (destination.exists() && !destination.delete()) throw AppUpdateException(UpdateError.DOWNLOAD)
            if (!temporary.renameTo(destination)) throw AppUpdateException(UpdateError.DOWNLOAD)
        } finally {
            temporary.delete()
        }
    }

    companion object {
        private fun defaultClient() = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.MINUTES)
            .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("User-Agent", "MangaKo-Android-Updater").build()) }
            .build()

        private fun defaultApi() = Retrofit.Builder()
            .baseUrl("https://api.github.com/")
            .client(defaultClient().newBuilder().callTimeout(30, TimeUnit.SECONDS).build())
            .addConverterFactory(GsonConverterFactory.create())
            .build().create(GitHubReleasesApi::class.java)
    }
}
