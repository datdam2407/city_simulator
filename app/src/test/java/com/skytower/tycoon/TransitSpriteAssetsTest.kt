package com.skytower.tycoon

import com.skytower.tycoon.engine.MetroLivery
import com.skytower.tycoon.engine.TransitSpriteLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer

class TransitSpriteAssetsTest {

    private fun assetsRoot(): File {
        val direct = File("src/main/assets")
        return if (direct.exists()) direct else File("app/src/main/assets")
    }

    private fun readPngDimensions(file: File): Pair<Int, Int> {
        val bytes = file.readBytes()
        assertTrue("${file.path} must have valid PNG signature", bytes.size >= 24)
        assertEquals(0x89.toByte(), bytes[0])
        assertEquals('P'.code.toByte(), bytes[1])
        assertEquals('N'.code.toByte(), bytes[2])
        assertEquals('G'.code.toByte(), bytes[3])
        val bb = ByteBuffer.wrap(bytes, 16, 8)
        return bb.int to bb.int
    }

    @Test
    fun `all 4 metro liveries sky train and fx PNG sprites exist with exact pixel dimensions`() {
        val root = assetsRoot()
        for (livery in MetroLivery.entries) {
            val dir = File(root, livery.assetFolder)
            assertTrue("Missing folder ${dir.path}", dir.isDirectory)

            assertEquals(48 to 16, readPngDimensions(File(dir, "train_head_closed.png")))
            assertEquals(48 to 16, readPngDimensions(File(dir, "train_head_open.png")))
            assertEquals(96 to 16, readPngDimensions(File(dir, "train_head_sheet.png")))
            assertEquals(48 to 16, readPngDimensions(File(dir, "train_mid_closed.png")))
            assertEquals(48 to 16, readPngDimensions(File(dir, "train_mid_open.png")))
            assertEquals(96 to 16, readPngDimensions(File(dir, "train_mid_sheet.png")))
            assertEquals(48 to 16, readPngDimensions(File(dir, "train_tail_closed.png")))
            assertEquals(48 to 16, readPngDimensions(File(dir, "train_tail_open.png")))
            assertEquals(96 to 16, readPngDimensions(File(dir, "train_tail_sheet.png")))
            assertEquals(198 to 16, readPngDimensions(File(dir, "train_consist_closed.png")))
            assertEquals(198 to 16, readPngDimensions(File(dir, "train_consist_open.png")))
        }

        // Light-green elevated Sky-Train (36x8)
        assertEquals(36 to 8, readPngDimensions(File(root, TransitSpriteLoader.SKY_TRAIN_DAY_PATH)))
        assertEquals(36 to 8, readPngDimensions(File(root, TransitSpriteLoader.SKY_TRAIN_NIGHT_PATH)))
        assertEquals(36 to 8, readPngDimensions(File(root, "sprites/sky_train/sky_train.png")))

        // FX sprites
        assertEquals(48 to 16, readPngDimensions(File(root, TransitSpriteLoader.HEADLIGHT_CONE_PATH)))
        assertEquals(2 to 16, readPngDimensions(File(root, TransitSpriteLoader.GANGWAY_PATH)))
        assertEquals(32 to 8, readPngDimensions(File(root, TransitSpriteLoader.BRAKE_SPARKS_PATH)))
    }

    @Test
    fun `pixel decode options strictly disable scaling for crisp nearest-neighbor pixel art`() {
        val opts = TransitSpriteLoader.createPixelDecodeOptions()
        assertFalse("BitmapFactory.Options.inScaled must be false", opts.inScaled)
    }
}
