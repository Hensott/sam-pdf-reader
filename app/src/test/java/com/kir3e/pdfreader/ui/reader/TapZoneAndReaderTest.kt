package com.kir3e.pdfreader.ui.reader

import com.kir3e.pdfreader.ui.reader.components.TapZone
import com.kir3e.pdfreader.ui.reader.components.resolveTapZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TapZoneAndReaderTest {

    @Test
    fun `resolveTapZone maps left 30 center 40 right 30 correctly`() {
        val width = 1000f

        assertEquals(TapZone.LEFT_PREVIOUS, resolveTapZone(0f, width))
        assertEquals(TapZone.LEFT_PREVIOUS, resolveTapZone(299f, width))

        assertEquals(TapZone.CENTER_TOGGLE, resolveTapZone(300f, width))
        assertEquals(TapZone.CENTER_TOGGLE, resolveTapZone(500f, width))
        assertEquals(TapZone.CENTER_TOGGLE, resolveTapZone(700f, width))

        assertEquals(TapZone.RIGHT_NEXT, resolveTapZone(701f, width))
        assertEquals(TapZone.RIGHT_NEXT, resolveTapZone(1000f, width))
    }

    @Test
    fun `ReaderUiState displayPageNumber clamps safely and defaults HUD visible`() {
        val emptyState = ReaderUiState(totalPages = 0, currentPageIndex = 0)
        assertTrue(emptyState.isHudVisible)
        assertEquals(0, emptyState.displayPageNumber)
        assertEquals(1, ReaderUiState(totalPages = 10, currentPageIndex = 0).displayPageNumber)
        assertEquals(10, ReaderUiState(totalPages = 10, currentPageIndex = 25).displayPageNumber)
    }
}
