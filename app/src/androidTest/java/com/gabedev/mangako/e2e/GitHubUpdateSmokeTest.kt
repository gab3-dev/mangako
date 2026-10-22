package com.gabedev.mangako.e2e

import androidx.test.platform.app.InstrumentationRegistry
import com.gabedev.mangako.updates.AppUpdateException
import com.gabedev.mangako.updates.AppVersion
import com.gabedev.mangako.updates.GitHubReleaseRepository
import com.gabedev.mangako.updates.UpdateError
import com.gabedev.mangako.updates.verifyUpdateApk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test

class GitHubUpdateSmokeTest {
    @Suppress("DEPRECATION")
    @Test fun latestStableReleaseAndApkCanBeFetchedAndVerified() = runBlocking {
        assumeTrue(InstrumentationRegistry.getArguments().getString("appUpdateSmoke") == "true")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repository = GitHubReleaseRepository()
        val release = repository.latest()
        assertNotNull(AppVersion.parse(release.tag))
        val file = context.cacheDir.resolve("github-update-smoke.apk")
        try {
            repository.download(release, file) { }
            assertEquals(release.apkSize, file.length())
            val info = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
            assertEquals("com.gabedev.mangako", info?.packageName)
            // A real release APK must not be offered as an in-place update to a debug package.
            if (context.packageName.endsWith(".debug")) {
                var failure: AppUpdateException? = null
                try { verifyUpdateApk(context.packageManager, context.packageName, file) }
                catch (error: AppUpdateException) { failure = error }
                assertEquals(UpdateError.INCOMPATIBLE_APK, failure?.reason)
            }
        } finally {
            file.delete()
        }
    }
}
