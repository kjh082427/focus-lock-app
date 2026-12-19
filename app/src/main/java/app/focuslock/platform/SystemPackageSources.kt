package app.focuslock.platform

import android.content.ComponentName
import android.content.Context
import android.content.Intent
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
        val services = runCatching {
            context.packageManager.queryIntentServices(Intent("android.telecom.InCallService"), 0)
                .map { it.serviceInfo.packageName }
        }.getOrDefault(emptyList())
        return (services + listOfNotNull(dialer())).distinct()
    }

    override fun keyboard(): String? = runCatching {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.let { ComponentName.unflattenFromString(it)?.packageName }
    }.getOrNull()

    override fun systemUi() = "com.android.systemui"
    override fun self(): String = context.packageName
}
