package com.muzrc.devguard.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build

data class InstalledAppItem(
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val isRecommendedBank: Boolean
)

object AppCatalogHelper {

    private val knownMalaysianFinancePackages = setOf(
        "com.maybank2u.life",
        "com.maybank2u.m2umobile",
        "com.cimbmalaysia.octo",
        "my.com.cimb.cimbclicks",
        "my.com.tngdigital.ewallet",
        "com.rhbgroup.rhbmobilebanking",
        "com.rhbgroup.rhbnow",
        "com.publicbank.pbengage",
        "com.pbb.mypb",
        "com.bankislam.bimbmobile",
        "com.bankislam.go",
        "my.com.hongleongconnect.mobileconnect",
        "com.ambank.amonline",
        "com.affinbank.affinalways",
        "my.com.alliancebank.allianceonline",
        "com.bsn.mybsn",
        "com.bankrakyat.irakyat",
        "com.muamalat.imovie",
        "my.com.agrobank.agronet",
        "my.com.gxbank.app",
        "my.com.myboost",
        "my.com.boostbank.app",
        "my.com.aeonbank.mobile",
        "com.setel.mobile",
        "com.bigpayme.mobile",
        "com.grabtaxi.passenger",
        "com.shopee.my",
        "com.uob.mighty.my",
        "com.ocbc.mobilemy",
        "com.hsbc.hsbcmalaysia",
        "com.sc.my.mobilebanking",
        "my.gov.mydigitalid"
    )

    private val financeKeywords = listOf(
        "bank", "mae", "maybank", "cimb", "octo", "tng", "ewallet", "wallet",
        "rhb", "pbengage", "mypb", "bimb", "hongleong", "hlb", "amonline",
        "affin", "alliance", "bsn", "rakyat", "muamalat", "gxbank", "aeon",
        "boost", "bigpay", "setel", "duitnow", "uob", "ocbc", "hsbc", "pay"
    )

    fun loadLaunchableApps(context: Context): List<InstalledAppItem> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val seenPackages = HashSet<String>()
        val items = ArrayList<InstalledAppItem>()

        for (ri in resolveInfos) {
            val activityInfo = ri.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            if (pkg == context.packageName || !seenPackages.add(pkg)) continue

            val label = runCatching { ri.loadLabel(pm).toString() }
                .getOrDefault(pkg)
                .ifBlank { pkg }
            val icon = runCatching { ri.loadIcon(pm) }.getOrNull()

            items.add(
                InstalledAppItem(
                    packageName = pkg,
                    label = label,
                    icon = icon,
                    isRecommendedBank = isLikelyFinanceApp(pkg, label)
                )
            )
        }

        return items.sortedWith(
            compareByDescending<InstalledAppItem> { it.isRecommendedBank }
                .thenBy { it.label.lowercase() }
        )
    }

    fun getAppLabel(context: Context, packageName: String): String {
        val pm = context.packageManager
        return try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo).toString().ifBlank { packageName }
        } catch (_: Exception) {
            packageName
        }
    }

    private fun isLikelyFinanceApp(packageName: String, label: String): Boolean {
        val pkgLower = packageName.lowercase()
        if (pkgLower in knownMalaysianFinancePackages) return true
        val combined = "$pkgLower ${label.lowercase()}"
        return financeKeywords.any { keyword -> combined.contains(keyword) }
    }
}
