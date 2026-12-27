package fr.camelehome.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import androidx.core.net.toUri
import fr.camelehome.domain.AppInfo
import fr.camelehome.domain.AppKey
import fr.camelehome.domain.DeclaredCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** Lecture par [LauncherApps] : couvre les profils et ne demande aucune permission. */
class SystemAppSource(private val context: Context) : AppSource {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)

    override val apps: Flow<List<AppInfo>> = callbackFlow {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageAdded(packageName: String, user: UserHandle) = changed()
            override fun onPackageRemoved(packageName: String, user: UserHandle) = changed()
            override fun onPackageChanged(packageName: String, user: UserHandle) = changed()
            override fun onPackagesAvailable(names: Array<String>, user: UserHandle, replacing: Boolean) = changed()
            override fun onPackagesUnavailable(names: Array<String>, user: UserHandle, replacing: Boolean) = changed()
            private fun changed() {
                trySend(Unit)
            }
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        trySend(Unit)
        awaitClose { launcherApps.unregisterCallback(callback) }
    }.conflate().map { load() }.flowOn(Dispatchers.Default)

    private fun load(): List<AppInfo> = users.userProfiles.flatMap { user ->
        val serial = users.getSerialNumberForUser(user)
        launcherApps.getActivityList(null, user)
            .filter { it.componentName.packageName != context.packageName }
            .map { it.toAppInfo(serial) }
    }

    private fun LauncherActivityInfo.toAppInfo(serial: Long) = AppInfo(
        key = AppKey(componentName.packageName, componentName.className, serial),
        label = label.toString(),
        installedAt = firstInstallTime,
        category = declaredCategory(applicationInfo.category),
        isSystem = applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0,
    )

    private fun declaredCategory(category: Int) = when (category) {
        ApplicationInfo.CATEGORY_GAME -> DeclaredCategory.GAME
        ApplicationInfo.CATEGORY_AUDIO -> DeclaredCategory.AUDIO
        ApplicationInfo.CATEGORY_VIDEO -> DeclaredCategory.VIDEO
        ApplicationInfo.CATEGORY_IMAGE -> DeclaredCategory.IMAGE
        ApplicationInfo.CATEGORY_SOCIAL -> DeclaredCategory.SOCIAL
        ApplicationInfo.CATEGORY_NEWS -> DeclaredCategory.NEWS
        ApplicationInfo.CATEGORY_MAPS -> DeclaredCategory.MAPS
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> DeclaredCategory.PRODUCTIVITY
        ApplicationInfo.CATEGORY_ACCESSIBILITY -> DeclaredCategory.ACCESSIBILITY
        else -> DeclaredCategory.UNDEFINED
    }

    override fun defaultPackages(): List<String> = listOf(
        Intent(Intent.ACTION_DIAL),
        Intent(Intent.ACTION_SENDTO, "smsto:".toUri()),
        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
        Intent(Intent.ACTION_VIEW, "https://".toUri()),
        Intent(Intent.ACTION_VIEW, "geo:0,0".toUri()),
        Intent(Intent.ACTION_SENDTO, "mailto:".toUri()),
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR),
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY),
        Intent(Settings.ACTION_SETTINGS),
    ).mapNotNull { context.packageManager.resolveActivity(it, 0)?.activityInfo?.packageName }.distinct()

    private fun user(serial: Long): UserHandle? = users.getUserForSerialNumber(serial)

    private fun activity(key: AppKey): LauncherActivityInfo? = user(key.userSerial)?.let { user ->
        launcherApps.getActivityList(key.packageName, user)
            .firstOrNull { it.componentName.className == key.activityName }
    }

    override fun icon(key: AppKey): Drawable? = activity(key)?.getBadgedIcon(0)

    override fun launch(key: AppKey): Boolean {
        val info = activity(key) ?: return false
        return attempt { launcherApps.startMainActivity(info.componentName, info.user, null, null) }
    }

    override fun openDetails(key: AppKey) {
        val info = activity(key) ?: return
        attempt { launcherApps.startAppDetailsActivity(info.componentName, info.user, null, null) }
    }

    override fun uninstall(key: AppKey) {
        val intent = Intent(Intent.ACTION_DELETE, "package:${key.packageName}".toUri())
            .putExtra(Intent.EXTRA_USER, user(key.userSerial))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        attempt { context.startActivity(intent) }
    }

    override fun shortcuts(key: AppKey): List<Shortcut> {
        // Réservé au launcher par défaut.
        val user = user(key.userSerial)?.takeIf { launcherApps.hasShortcutHostPermission() } ?: return emptyList()
        val query = LauncherApps.ShortcutQuery().setPackage(key.packageName).setQueryFlags(
            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC,
        )
        return launcherApps.getShortcuts(query, user).orEmpty()
            .filter(ShortcutInfo::isEnabled)
            .sortedBy { it.rank }
            .take(MAX_SHORTCUTS)
            .map { Shortcut(it.id, (it.shortLabel ?: it.id).toString(), key.packageName, key.userSerial) }
    }

    override fun startShortcut(shortcut: Shortcut) {
        val user = user(shortcut.userSerial) ?: return
        attempt { launcherApps.startShortcut(shortcut.packageName, shortcut.id, null, null, user) }
    }

    /** L'application peut avoir disparu ou refuser l'ouverture entre l'affichage et l'appui. */
    private fun attempt(action: () -> Unit): Boolean = runCatching(action)
        .onFailure { Log.w("Camelehome", "Action impossible sur une application", it) }
        .isSuccess

    private companion object {
        const val MAX_SHORTCUTS = 5
    }
}
