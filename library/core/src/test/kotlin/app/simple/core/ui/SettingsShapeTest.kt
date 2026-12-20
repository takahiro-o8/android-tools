package app.simple.core.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsShapeTest {
    @Test
    fun singleItemHasAllOuterCorners() {
        assertEquals(RoundedCornerShape(20.dp), segmentedItemShape(0, 1))
    }

    @Test
    fun multipleItemsRoundOuterEndsAndTightenInnerCorners() {
        assertEquals(
            RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 6.dp),
            segmentedItemShape(0, 3),
        )
        assertEquals(
            RoundedCornerShape(6.dp),
            segmentedItemShape(1, 3),
        )
        assertEquals(
            RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
            segmentedItemShape(2, 3),
        )
    }
}
