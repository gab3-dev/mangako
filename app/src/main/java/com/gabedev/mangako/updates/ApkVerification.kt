package com.gabedev.mangako.updates

import android.content.pm.PackageManager
import android.os.Build
import java.io.File

@Suppress("DEPRECATION")
internal fun verifyUpdateApk(packageManager: PackageManager, installedPackage: String, file: File) {
    val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    val archive = packageManager.getPackageArchiveInfo(file.absolutePath, flags)
        ?: throw AppUpdateException(UpdateError.INVALID_APK)
    val installed = packageManager.getPackageInfo(installedPackage, flags)
    val archiveCode = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode else archive.versionCode.toLong()
    val installedCode = if (Build.VERSION.SDK_INT >= 28) installed.longVersionCode else installed.versionCode.toLong()
    if (archive.packageName != installedPackage || archiveCode <= installedCode) {
        throw AppUpdateException(UpdateError.INCOMPATIBLE_APK)
    }
    val installedSignatures = if (Build.VERSION.SDK_INT >= 28) installed.signingInfo?.apkContentsSigners else installed.signatures
    val candidateSignatures = if (Build.VERSION.SDK_INT >= 28) {
        val info = archive.signingInfo
        if (info?.hasMultipleSigners() == true) info.apkContentsSigners else info?.signingCertificateHistory
    } else archive.signatures
    val requireExactSigners = if (Build.VERSION.SDK_INT >= 28) {
        archive.signingInfo?.hasMultipleSigners() == true || installed.signingInfo?.hasMultipleSigners() == true
    } else true
    if (installedSignatures.isNullOrEmpty() || candidateSignatures.isNullOrEmpty() ||
        !installedSignatures.all { signature -> candidateSignatures.any { it == signature } } ||
        (requireExactSigners && installedSignatures.toSet() != candidateSignatures.toSet())) {
        throw AppUpdateException(UpdateError.INCOMPATIBLE_APK)
    }
}
