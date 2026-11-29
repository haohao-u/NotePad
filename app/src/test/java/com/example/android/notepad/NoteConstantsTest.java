package com.example.android.notepad;

import org.junit.Test;

import java.util.Calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class NoteConstantsTest {

    @Test
    public void formatTimestamp_formatsYearMonthDayHourMinute() {
        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.NOVEMBER, 24, 9, 5, 0);
        String formatted = NoteConstants.formatTimestamp(cal.getTimeInMillis());
        assertEquals("2026-11-24 09:05", formatted);
    }

    @Test
    public void categoriesAndColors_areAligned() {
        assertEquals(NoteConstants.NOTE_COLOR_RES_IDS.length, NoteConstants.NOTE_COLOR_NAMES.length);
        assertEquals(NoteConstants.SORT_LABELS.length, NoteConstants.SORT_VALUES.length);
        assertEquals(NoteConstants.CATEGORY_ALL, NoteConstants.FILTER_CATEGORIES[0]);
        assertTrue(NoteConstants.NOTE_CATEGORIES.length >= 5);
    }
}
