package com.depthclock.wallpaper

import com.depthclock.wallpaper.model.DecorDepthLayer
import com.depthclock.wallpaper.model.DecorIconPreset
import com.depthclock.wallpaper.model.DecorTargetScreen
import com.depthclock.wallpaper.model.DecorationItem
import com.depthclock.wallpaper.model.DecorationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DecorationItemTest {

    @Test
    fun listRoundTripSerializationPreservesAllFields() {
        val items = listOf(
            DecorationItem(
                id = "ico1",
                type = DecorationType.ICON,
                iconPreset = DecorIconPreset.BUTTERFLY,
                posX = 0.28f,
                posY = 0.34f,
                sizeScale = 1.45f,
                rotationDeg = -22.5f,
                opacity = 0.88f,
                colorArgb = 0xFF93C5FD.toInt(),
                shadowStrength = 0.65f,
                depthLayer = DecorDepthLayer.BEHIND_SUBJECT,
                targetScreen = DecorTargetScreen.LOCK_ONLY
            ),
            DecorationItem(
                id = "png2",
                type = DecorationType.PNG_STICKER,
                imageFileName = "sticker_png2.png",
                posX = 0.72f,
                posY = 0.60f,
                sizeScale = 0.75f,
                rotationDeg = 18.0f,
                opacity = 0.95f,
                depthLayer = DecorDepthLayer.IN_FRONT,
                targetScreen = DecorTargetScreen.HOME_ONLY
            ),
            DecorationItem(
                id = "txt3",
                type = DecorationType.TEXT_EMOJI,
                text = "S23 ✨",
                posX = 0.50f,
                posY = 0.16f,
                sizeScale = 1.15f,
                colorArgb = 0xFFFDE68A.toInt(),
                depthLayer = DecorDepthLayer.IN_FRONT,
                targetScreen = DecorTargetScreen.BOTH
            )
        )

        val json = DecorationItem.listToJsonString(items)
        val restored = DecorationItem.listFromJsonString(json)

        assertEquals(3, restored.size)
        assertEquals(items[0], restored[0])
        assertEquals(items[1], restored[1])
        assertEquals(items[2], restored[2])
    }

    @Test
    fun targetScreenFilteringMatchesLockAndHomeCorrectly() {
        val lockItem = DecorationItem(targetScreen = DecorTargetScreen.LOCK_ONLY)
        val homeItem = DecorationItem(targetScreen = DecorTargetScreen.HOME_ONLY)
        val bothItem = DecorationItem(targetScreen = DecorTargetScreen.BOTH)

        assertTrue(lockItem.appliesTo(isHomeScreen = false))
        assertFalse(lockItem.appliesTo(isHomeScreen = true))

        assertFalse(homeItem.appliesTo(isHomeScreen = false))
        assertTrue(homeItem.appliesTo(isHomeScreen = true))

        assertTrue(bothItem.appliesTo(isHomeScreen = false))
        assertTrue(bothItem.appliesTo(isHomeScreen = true))
    }

    @Test
    fun outOfRangeAndUnknownValuesAreClampedOrDefaulted() {
        val raw = """[{"id":"bad1","type":"NOPE","iconPreset":"INVALID","posX":-2.0,"posY":5.0,"sizeScale":9.0,"rotationDeg":720.0,"opacity":0.01,"shadowStrength":3.0,"depthLayer":"BAD","targetScreen":"BAD"}]"""
        val items = DecorationItem.listFromJsonString(raw)

        assertEquals(1, items.size)
        val item = items[0]
        assertEquals(DecorationType.ICON, item.type)
        assertEquals(DecorIconPreset.SPARKLE, item.iconPreset)
        assertEquals(0.05f, item.posX, 0.001f)
        assertEquals(0.95f, item.posY, 0.001f)
        assertEquals(3.0f, item.sizeScale, 0.001f)
        assertEquals(180f, item.rotationDeg, 0.001f)
        assertEquals(0.15f, item.opacity, 0.001f)
        assertEquals(1.0f, item.shadowStrength, 0.001f)
        assertEquals(DecorDepthLayer.BEHIND_SUBJECT, item.depthLayer)
        assertEquals(DecorTargetScreen.LOCK_ONLY, item.targetScreen)
    }

    @Test
    fun malformedJsonReturnsEmptyListSafely() {
        assertTrue(DecorationItem.listFromJsonString(null).isEmpty())
        assertTrue(DecorationItem.listFromJsonString("").isEmpty())
        assertTrue(DecorationItem.listFromJsonString("{bad json").isEmpty())
    }
}
