package com.example.lab7.ui.main;

import org.junit.Test;

import java.util.Calendar;
import java.util.TimeZone;

import static org.junit.Assert.assertEquals;

public class AdvancedSearchTest {

    @Test
    public void localDate_mapsUtcMidnightToLocalDayRange() {
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(2026, Calendar.DECEMBER, 14, 0, 0, 0);
        long utcMs = utc.getTimeInMillis();

        Calendar expectedStart = Calendar.getInstance();
        expectedStart.clear();
        expectedStart.set(2026, Calendar.DECEMBER, 14, 0, 0, 0);

        Calendar expectedEnd = (Calendar) expectedStart.clone();
        expectedEnd.add(Calendar.DATE, 1);

        assertEquals(expectedStart.getTimeInMillis(), AdvancedSearch.localDate(utcMs, 0));
        assertEquals(expectedEnd.getTimeInMillis(), AdvancedSearch.localDate(utcMs, 1));
    }
}
