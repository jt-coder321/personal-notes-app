package com.jt.notes

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.jt.notes.ui.NoteColors
import com.jt.notes.ui.Themes
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteColorTest {
    private fun contrast(a: Color, b: Color): Float {
        val l1 = maxOf(a.luminance(), b.luminance())
        val l2 = minOf(a.luminance(), b.luminance())
        return (l1 + 0.05f) / (l2 + 0.05f)
    }

    @Test fun textIsReadableOnEveryNoteColor() {
        val palettes = Themes.all.mapNotNull { it.palette } + Themes.classicPreview + Themes.classicDarkPreview
        for (p in palettes) {
            for (i in 1 until NoteColors.size) {
                val bg = if (p.dark) NoteColors[i].second else NoteColors[i].first
                assertTrue("color $i dark=${p.dark} ink=${p.ink}", contrast(p.ink, bg) >= 4.5f)
            }
        }
    }

    @Test fun darkTintsKeepTheirHue() {
        // Each dark tint must be clearly lighter than near-black, so it still reads as its color.
        for (i in 1 until NoteColors.size) {
            assertTrue("color $i too dark", NoteColors[i].second.luminance() > 0.025f)
        }
    }
}
