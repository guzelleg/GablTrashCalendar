package at.gabl.calendar

import android.app.Application
import at.gabl.calendar.data.GablRepository
import at.gabl.calendar.data.UserPreferencesStore
import at.gabl.calendar.notifications.NotificationHelper

class GablApplication : Application() {

    lateinit var repository: GablRepository
        private set

    lateinit var preferencesStore: UserPreferencesStore
        private set

    override fun onCreate() {
        super.onCreate()
        repository = GablRepository(this)
        preferencesStore = UserPreferencesStore(this)
        NotificationHelper.createChannels(this)
    }
}
