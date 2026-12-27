package app.focuslock.platform

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager

/** Queries the system on every call (defaults can change); no QUERY_ALL_PACKAGES needed. */
class SystemPackageSources(private val context: Context) : PackageSources {
    // RoleManager.getRoleHolders is @SystemApi, so use the public default-app lookups.
    override fun dialer(): String? =
        runCatching { context.getSystemService(TelecomManager::class.java).defaultDialerPackage }.getOrNull()

    override fun sms(): String? =
        runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull()

    override fun inCallUi(): List<String> {
        val dialer = dialer()
        val services = runCatching {
            context.packageManager.queryIntentServices(Intent("android.telecom.InCallService"), PackageManager.GET_META_DATA)
                .filter { it.serviceInfo.metaData?.getBoolean(TelecomManager.METADATA_IN_CALL_SERVICE_UI) == true }
                .map { it.serviceInfo.packageName }
        }.getOrDefault(emptyList())
        return (services + listOfNotNull(dialer)).distinct()
    }

    override fun keyboard(): String? = runCatching {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.let { ComponentName.unflattenFromString(it)?.packageName }
    }.getOrNull()

    // Emergency dialer package on Samsung must be confirmed on the phone.
    override fun systemPackages() = listOf("com.android.systemui", "com.android.phone", "com.android.server.telecom")
    override fun self(): String = context.packageName
    override fun chosen(): Set<String> = AllowedApps.chosen.value
    override fun pickers(): List<String> = listOf(
        Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),
        Intent(MediaStore.ACTION_PICK_IMAGES),
    ).mapNotNull { resolve(it) }

    private fun resolve(i: Intent): String? =
        runCatching { context.packageManager.resolveActivity(i, 0)?.activityInfo?.packageName }.getOrNull()?.takeIf { it != "android" }

    /** 허용 앱으로 고를 수 없는 앱: 이미 되는 전화·문자, 이 앱, 잠금을 풀 길이 되는 설정, 홈 화면. */
    fun notChoosable(): Set<String> {
        val settings = listOf(Settings.ACTION_SETTINGS, Settings.ACTION_ACCESSIBILITY_SETTINGS, Settings.ACTION_APPLICATION_SETTINGS)
            .mapNotNull { resolve(Intent(it)) }
        val homes = runCatching {
            context.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                .map { it.activityInfo.packageName }
        }.getOrDefault(emptyList())
        return (settings + homes + systemPackages() + inCallUi() + listOfNotNull(dialer(), sms(), self()) + "com.android.settings").toSet()
    }
}
