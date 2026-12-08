package de.steppicrew.kladde.diary

import de.steppicrew.kladde.model.DataPoint
import de.steppicrew.kladde.model.WELLBEING_FIT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class IllnessKindTest {
    private fun point(option: String?) = DataPoint("p", "t", Instant.EPOCH, ZoneOffset.UTC, subType = option, day = LocalDate.EPOCH)

    @Test
    fun `still ill, the day before's kind is taken over`() {
        assertEquals(
            KindChange(FieldValue.Choice("infection")),
            kindAfter(FieldValue.Choice("weak"), null, point("coming_on"), point("infection")),
        )
    }

    @Test
    fun `a kind set today stays`() {
        assertNull(kindAfter(FieldValue.Choice("weak"), point("injury"), point("weak"), point("infection")))
    }

    @Test
    fun `fit the day before, or no kind then, takes nothing over`() {
        assertNull(kindAfter(FieldValue.Choice("weak"), null, point(WELLBEING_FIT), point("infection")))
        assertNull(kindAfter(FieldValue.Choice("weak"), null, null, null))
    }

    @Test
    fun `fit or no state clears the kind, if there is one`() {
        assertEquals(KindChange(null), kindAfter(FieldValue.Choice(WELLBEING_FIT), point("pain"), null, null))
        assertEquals(KindChange(null), kindAfter(null, point("pain"), null, null))
        assertNull(kindAfter(FieldValue.Choice(WELLBEING_FIT), null, null, null))
    }

    @Test
    fun `a typed name doesn't change the kind`() {
        assertNull(kindAfter(FieldValue.Named("weak", "Grippe"), point("infection"), null, null))
    }
}
