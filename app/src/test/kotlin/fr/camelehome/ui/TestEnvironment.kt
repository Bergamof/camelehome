package fr.camelehome.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import fr.camelehome.context.DeviceContext
import fr.camelehome.context.Position
import fr.camelehome.context.UsageEvent
import fr.camelehome.data.AppDatabase
import fr.camelehome.data.AppSource
import fr.camelehome.data.SettingsStore
import fr.camelehome.data.Shortcut
import fr.camelehome.domain.AppInfo
import fr.camelehome.domain.AppKey
import fr.camelehome.domain.DeclaredCategory
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow

fun testApp(packageName: String, label: String, category: DeclaredCategory = DeclaredCategory.UNDEFINED) =
    AppInfo(AppKey(packageName, "Main", 0), label, 0, category)

val FACEBOOK = testApp("com.facebook.katana", "Facebook")
val BIRDS = testApp("com.rovio.baba", "Angry Birds")
val MAIL = testApp("com.google.android.gm", "Gmail")

class FakeAppSource(initial: List<AppInfo> = listOf(FACEBOOK, BIRDS, MAIL)) : AppSource {
    override val apps = MutableStateFlow(initial)
    val launched = mutableListOf<AppKey>()

    override fun defaultPackages() = listOf(MAIL.key.packageName)
    override fun icon(key: AppKey): Drawable = ColorDrawable(Color.GREEN)
    override fun launch(key: AppKey) = launched.add(key)
    override fun openDetails(key: AppKey) = Unit
    override fun uninstall(key: AppKey) = Unit
    override fun shortcuts(key: AppKey) = emptyList<Shortcut>()
    override fun startShortcut(shortcut: Shortcut) = Unit
}

class FakeDeviceContext : DeviceContext {
    var headset = false
    var position: Position? = null
    var usage: List<UsageEvent>? = null

    override fun headset() = headset
    override fun charging() = false
    override suspend fun position() = position
    override fun usageSince(since: Long) = usage?.filter { it.time >= since }
}

/** Base en mémoire et réglages jetables. */
/** Un mardi à 8 h 00, heure universelle. */
const val NOW = 1_735_632_000_000L

class TestEnvironment {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    val settings = SettingsStore(
        PreferenceDataStoreFactory.create {
            File(context.cacheDir, "${UUID.randomUUID()}.preferences_pb")
        },
    )
    val source = FakeAppSource()
    val device = FakeDeviceContext()
    var now = NOW

    fun model() = LauncherViewModel(source, database, settings, device) { now }
}
