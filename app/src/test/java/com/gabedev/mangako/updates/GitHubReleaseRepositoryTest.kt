package com.gabedev.mangako.updates

import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.security.MessageDigest
import kotlin.test.assertFailsWith

class GitHubReleaseRepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    private fun dto() = GitHubReleaseDto(
        "v0.1.10", "MangaKo 0.1.10", "## Changes\nNew features", "https://github.com/gab3-dev/mangako/releases/tag/v0.1.10", false, false,
        listOf(GitHubAssetDto("MangaKo-v0.1.10.apk", "https://github.com/gab3-dev/mangako/releases/download/v0.1.10/MangaKo-v0.1.10.apk", 4, null)),
    )

    @Test fun `versions are compared numerically and debug suffix is handled`() {
        val release = dto().toRelease()
        assertTrue(release.isNewerThan("0.1.9"))
        assertTrue(release.isNewerThan("0.1.9-debug"))
        assertFalse(release.isNewerThan("0.1.10"))
        assertFalse(release.isNewerThan("0.2.0"))
        assertNull(AppVersion.parse("0.1.11-beta"))
        assertNull(AppVersion.parse("../../evil"))
        assertNull(AppVersion.parse("0.999999999999999999999999999999"))
    }

    @Test fun `draft prerelease wrong repository and missing APK are rejected`() {
        for (invalid in listOf(
            dto().copy(draft = true), dto().copy(prerelease = true), dto().copy(assets = emptyList()),
            dto().copy(assets = listOf(dto().assets!!.single().copy(url = "https://example.com/fake.apk"))),
            dto().copy(assets = listOf(dto().assets!!.single().copy(digest = "not-a-digest"))),
            dto().copy(assets = listOf(dto().assets!!.single().copy(size = MAX_APK_BYTES + 1))),
        )) {
            assertEquals(UpdateError.INVALID_RELEASE, assertFailsWith<AppUpdateException> { invalid.toRelease() }.reason)
        }
    }

    @Test fun `latest release uses public GitHub endpoint and preserves changelog`() = runBlocking {
        val server = MockWebServer()
        server.enqueue(MockResponse().setBody("""{
            "tag_name":"v0.1.10","name":"New release","body":"Changes here",
            "html_url":"https://github.com/gab3-dev/mangako/releases/tag/v0.1.10",
            "draft":false,"prerelease":false,"assets":[{
              "name":"MangaKo-v0.1.10.apk","browser_download_url":"https://github.com/gab3-dev/mangako/releases/download/v0.1.10/MangaKo-v0.1.10.apk","size":4
            }]}"""))
        server.start()
        try {
            val api = Retrofit.Builder().baseUrl(server.url("/")).addConverterFactory(GsonConverterFactory.create()).build().create(GitHubReleasesApi::class.java)
            val release = GitHubReleaseRepository(api, OkHttpClient()).latest()
            assertEquals("Changes here", release.changelog)
            val request = server.takeRequest()
            assertEquals("/repos/gab3-dev/mangako/releases/latest", request.path)
            assertNull(request.getHeader("Authorization"))
            assertEquals("application/vnd.github+json", request.getHeader("Accept"))
        } finally { server.shutdown() }
    }

    @Test fun `download validates size and SHA256 and atomically publishes file`() = runBlocking {
        val bytes = "data".encodeToByteArray()
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        val repository = repositoryWithBytes(bytes)
        val target = folder.root.resolve("update.apk")
        repository.download(dto().toRelease().copy(sha256 = hash), target) { }
        assertArrayEquals(bytes, target.readBytes())
        assertFalse(folder.root.resolve("update.apk.part").exists())
    }

    @Test fun `bad hash or truncated APK leaves no installable file`() = runBlocking {
        for (release in listOf(dto().toRelease().copy(sha256 = "0".repeat(64)), dto().toRelease().copy(apkSize = 6))) {
            val target = folder.root.resolve("invalid.apk")
            assertEquals(UpdateError.INVALID_APK, assertFailsWith<AppUpdateException> {
                repositoryWithBytes("data".encodeToByteArray()).download(release, target) { }
            }.reason)
            assertFalse(target.exists())
            assertFalse(folder.root.resolve("invalid.apk.part").exists())
        }
    }

    private fun repositoryWithBytes(bytes: ByteArray): GitHubReleaseRepository {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body(bytes.toResponseBody()).build()
        }.build()
        return GitHubReleaseRepository(mockk(), client)
    }
}
