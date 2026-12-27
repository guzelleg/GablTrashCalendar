package at.gabl.calendar

import at.gabl.calendar.data.model.CategorySelection
import at.gabl.calendar.data.model.ReminderConfig
import at.gabl.calendar.data.model.SavedAddressConfig
import at.gabl.calendar.data.model.UserPreferencesState
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class UserPreferencesStateTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val evening = ReminderConfig(enabled = true, perPickupEnabled = true)

    private fun address(id: String) = SavedAddressConfig(id, "m", "M", "a$id", "Street $id", "M")

    @Test
    fun `reminders saved by an older version move to every address`() {
        val oldJson = """
            {"savedAddresses":[
              {"id":"1","municipalityId":"m","municipalityName":"M","addressId":"a","addressLabel":"A","locality":"M"},
              {"id":"2","municipalityId":"m","municipalityName":"M","addressId":"b","addressLabel":"B","locality":"M"}],
             "activeAddressId":"1",
             "reminderConfig":{"enabled":true,"perPickupEnabled":true,"daysBefore":2,"perPickupHour":19}}
        """
        val migrated = json.decodeFromString<UserPreferencesState>(oldJson).withRemindersPerAddress()
        val expected = evening.copy(daysBefore = 2, perPickupHour = 19)
        assertEquals(listOf(expected, expected), migrated.savedAddresses.map { it.reminders })

        // Changing one address, saving and loading again leaves the other alone
        val changed = migrated.withReminders("1", expected.disabled())
        val reloaded = json.decodeFromString<UserPreferencesState>(json.encodeToString(changed)).withRemindersPerAddress()
        assertEquals(changed, reloaded)
        assertEquals(listOf(false, true), reloaded.savedAddresses.map { it.reminders.enabled })

        // A new address starts without reminders
        assertFalse(reloaded.withAddress(address("3")).savedAddresses.last().reminders.enabled)
    }

    @Test
    fun `changing the waste types of an address keeps its reminders`() {
        val state = UserPreferencesState(savedAddresses = listOf(address("1"), address("2")))
            .withReminders("1", evening)
        val edited = address("1").copy(categorySelections = mapOf("RM" to CategorySelection()))

        val updated = state.withAddress(edited)

        assertEquals(listOf("1", "2"), updated.savedAddresses.map { it.id })
        assertEquals(evening, updated.savedAddresses.first().reminders)
        assertEquals(edited.categorySelections, updated.savedAddresses.first().categorySelections)
    }
}
