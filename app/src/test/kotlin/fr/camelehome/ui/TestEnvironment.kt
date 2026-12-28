package fr.camelehome.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.view.View
import android.widget.TextView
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
import fr.camelehome.domain.Card
import fr.camelehome.domain.DeclaredCategory
import fr.camelehome.notifications.AppNotification
import fr.camelehome.notifications.NotificationSource
import fr.camelehome.widgets.CardSource
import fr.camelehome.widgets.MediaCommand
import fr.camelehome.widgets.WidgetGateway
import fr.camelehome.widgets.WidgetProvider
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking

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
    var onPosition: () -> Unit = {}

    override fun canLocate() = position != null

    override suspend fun position(): Position? {
        onPosition()
        return position
    }
    override fun usageSince(since: Long) = usage?.filter { it.time >= since }
}

class FakeNotifications : NotificationSource {
    override val notifications = MutableStateFlow(emptyList<AppNotification>())
    val replies = mutableListOf<String?>()
    var replyFails = false

    override fun open(id: String) = true
    override fun dismiss(id: String) {
        notifications.value = notifications.value.filterNot { it.id == id }
    }

    override fun act(id: String, actionIndex: Int, reply: String?): Boolean {
        if (replyFails) return false
        replies += reply
        return true
    }
}

class FakeCards : CardSource {
    var cards = emptyList<Card>()
    val commands = mutableListOf<MediaCommand>()

    override suspend fun cards(now: Long) = cards
    override fun media(command: MediaCommand) {
        commands += command
    }

    override fun open(card: Card) = Unit
}

class FakeWidgets : WidgetGateway {
    val unknown = mutableSetOf<Int>()

    override fun exists(widgetId: Int) = widgetId !in unknown

    val removed = mutableListOf<Int>()

    override fun providers() = listOf(WidgetProvider("a/b", 0, "Courrier", MAIL.key.packageName, 120))
    override fun createView(context: Context, widgetId: Int, widthDp: Int, heightDp: Int): View =
        TextView(context).apply { text = "widget $widgetId" }

    override fun remove(widgetId: Int) {
        removed += widgetId
    }
}

class FakeHost : HostActions {
    val requested = mutableListOf<Access>()
    val addedWidgets = mutableListOf<WidgetProvider>()

    override fun isGranted(access: Access) = false
    override fun request(access: Access) {
        requested += access
    }

    override fun openOwnDetails() = Unit
    override fun addWidget(provider: WidgetProvider) {
        addedWidgets += provider
    }
}

/** Base en mémoire et réglages jetables. */
/** Un mardi à 8 h 00, heure universelle. */
const val NOW = 1_735_632_000_000L

class TestEnvironment(onboarded: Boolean = true) {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    val settings = SettingsStore(
        PreferenceDataStoreFactory.create {
            File(context.cacheDir, "${UUID.randomUUID()}.preferences_pb")
        },
    )
    val source = FakeAppSource()
    val device = FakeDeviceContext()
    val notifications = FakeNotifications()
    val cards = FakeCards()
    val widgets = FakeWidgets()
    var now = NOW

    val host = FakeHost()

    init {
        if (onboarded) runBlocking { settings.setOnboardingDone() }
    }

    fun model() = LauncherViewModel(source, database, settings, device, notifications, cards, widgets) { now }
}
