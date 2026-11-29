package com.jt.notes

import com.jt.notes.ui.stripDueMarkers
import org.junit.Assert.assertEquals
import org.junit.Test

class DueMarkerTest {
    @Test fun dueDateIsRemovedFromItemText() {
        assertEquals("[ ] take Christmas tree out", stripDueMarkers("[ ] take Christmas tree out @due(2026-11-29)"))
    }

    @Test fun everyItemIsCleaned() {
        val body = "[ ] one @due(2026-11-29)\n[x] two\n  [ ] three @due(2027-01-02)"
        assertEquals("[ ] one\n[x] two\n  [ ] three", stripDueMarkers(body))
    }

    @Test fun realPhoneNumbersAndOtherDatesStay() {
        val text = "call 555-123-4567 on 2026-11-29"
        assertEquals(text, stripDueMarkers(text))
    }
}
