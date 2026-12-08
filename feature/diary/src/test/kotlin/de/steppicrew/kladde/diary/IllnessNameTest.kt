package de.steppicrew.kladde.diary

import de.steppicrew.kladde.model.DataPoint
import de.steppicrew.kladde.model.Tracker
import de.steppicrew.kladde.model.TrackerRole
import de.steppicrew.kladde.model.TrackerType
import de.steppicrew.kladde.model.WELLBEING_FIT
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class IllnessNameTest {
    private val health = Tracker("h", "Gesundheit", TrackerType.CHOICE, null, Instant.EPOCH, role = TrackerRole.WELLBEING)
    private val other = Tracker("o", "Kopfschmerz", TrackerType.CHOICE, null, Instant.EPOCH)

    private fun point(
        option: String?,
        note: String?,
    ) = DataPoint("p", "h", Instant.EPOCH, ZoneOffset.UTC, subType = option, note = note, day = LocalDate.EPOCH)

    @Test
    fun `still ill, the day before's name is taken over`() {
        assertEquals(
            FieldValue.Named("weak", "Erkältung"),
            withIllnessName(health, FieldValue.Choice("weak"), null, point("coming_on", "Erkältung")),
        )
    }

    @Test
    fun `the day's own name beats the day before's`() {
        assertEquals(
            FieldValue.Named("knocked_out", "Grippe"),
            withIllnessName(health, FieldValue.Choice("knocked_out"), point("weak", "Grippe"), point("weak", "Erkältung")),
        )
    }

    @Test
    fun `fit the day before, or no name, starts without one`() {
        assertEquals(FieldValue.Named("weak", null), withIllnessName(health, FieldValue.Choice("weak"), null, point(WELLBEING_FIT, "alt")))
        assertEquals(FieldValue.Named("weak", null), withIllnessName(health, FieldValue.Choice("weak"), null, null))
    }

    @Test
    fun `fit drops the name`() {
        assertEquals(
            FieldValue.Choice(WELLBEING_FIT),
            withIllnessName(health, FieldValue.Choice(WELLBEING_FIT), point("weak", "Grippe"), null),
        )
    }

    @Test
    fun `other fields and a typed name are left alone`() {
        assertEquals(FieldValue.Choice("x"), withIllnessName(other, FieldValue.Choice("x"), point("y", "n"), point("y", "n")))
        val typed = FieldValue.Named("weak", null)
        assertEquals(typed, withIllnessName(health, typed, point("weak", "Grippe"), null))
        assertEquals(null, withIllnessName(health, null, point("weak", "Grippe"), null))
    }
}
