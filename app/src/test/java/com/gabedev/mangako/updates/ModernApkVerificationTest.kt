package com.gabedev.mangako.updates

import android.app.Application
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.content.pm.SigningInfo
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import kotlin.test.assertFailsWith

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class ModernApkVerificationTest {
    private val file = File("/tmp/update.apk")
    private val name = "com.gabedev.mangako"
    private val original = Signature("1234")
    private val rotated = Signature("5678")

    private fun info(code: Long, current: Array<Signature>, history: Array<Signature> = current, multiple: Boolean = false): PackageInfo {
        val signing = mockk<SigningInfo>()
        every { signing.apkContentsSigners } returns current
        every { signing.signingCertificateHistory } returns history
        every { signing.hasMultipleSigners() } returns multiple
        return PackageInfo().apply {
            packageName = name
            longVersionCode = code
            signingInfo = signing
        }
    }

    private fun manager(candidate: PackageInfo) = mockk<PackageManager>().also { pm ->
        every { pm.getPackageInfo(name, any<Int>()) } returns info(12, arrayOf(original))
        every { pm.getPackageArchiveInfo(file.absolutePath, any<Int>()) } returns candidate
    }

    @Test fun `matching certificate and verified signing lineage are accepted`() {
        verifyUpdateApk(manager(info(13, arrayOf(original))), name, file)
        verifyUpdateApk(manager(info(13, arrayOf(rotated), arrayOf(original, rotated))), name, file)
    }

    @Test fun `unrelated certificate and changed multiple signer set are rejected`() {
        for (candidate in listOf(info(13, arrayOf(rotated)), info(13, arrayOf(original, rotated), multiple = true))) {
            assertEquals(UpdateError.INCOMPATIBLE_APK, assertFailsWith<AppUpdateException> {
                verifyUpdateApk(manager(candidate), name, file)
            }.reason)
        }
    }
}
