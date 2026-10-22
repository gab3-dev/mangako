package com.gabedev.mangako.updates

import android.app.Application
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertFailsWith

@Suppress("DEPRECATION")
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [27])
class ApkVerificationTest {
    private val file = File("/tmp/update.apk")
    private val packageName = "com.gabedev.mangako"

    private fun info(name: String = packageName, code: Int = 13, signature: String = "1234") = PackageInfo().apply {
        packageName = name
        versionCode = code
        signatures = arrayOf(Signature(signature))
    }

    private fun manager(archive: PackageInfo?): PackageManager = mockk<PackageManager>().also { pm ->
        every { pm.getPackageInfo(packageName, any<Int>()) } returns info(code = 12)
        every { pm.getPackageArchiveInfo(file.absolutePath, any<Int>()) } returns archive
    }

    @Test fun `newer APK with matching package and signing certificate is accepted`() {
        verifyUpdateApk(manager(info()), packageName, file)
    }

    @Test fun `package mismatch downgrade and wrong signer are rejected`() {
        for (archive in listOf(info(name = "another.app"), info(code = 12), info(code = 11), info(signature = "5678"))) {
            assertEquals(UpdateError.INCOMPATIBLE_APK, assertFailsWith<AppUpdateException> {
                verifyUpdateApk(manager(archive), packageName, file)
            }.reason)
        }
    }

    @Test fun `unparseable APK is rejected`() {
        assertEquals(UpdateError.INVALID_APK, assertFailsWith<AppUpdateException> {
            verifyUpdateApk(manager(null), packageName, file)
        }.reason)
    }
}
