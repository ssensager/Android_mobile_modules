package com.example.lab7.coach;

import org.junit.Test;
import java.util.Collections;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import static org.junit.Assert.*;

public class ServiceTest {
    @Test public void requestAndResponse() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setBody("{\"choices\":[{\"message\":{\"content\":\" тест \"}}]}"));
            server.enqueue(new MockResponse().setBody("{\"choices\":[]}"));
            server.enqueue(new MockResponse().setResponseCode(429));
            CoachApi api = CoachApi.create(server.url("/v1/").toString(), "fixture");
            CoachApi.Request body = new CoachApi.Request(Collections.singletonList(
                    new CoachApi.Message("user", "нагрузка")));
            assertEquals("тест", api.complete(body).execute().body().answer());
            RecordedRequest sent = server.takeRequest();
            assertEquals("/v1/chat/completions", sent.getPath());
            assertEquals("Bearer fixture", sent.getHeader("Authorization"));
            assertTrue(sent.getBody().readUtf8().contains("нагрузка"));
            assertEquals("", api.complete(body).execute().body().answer());
            assertEquals(429, api.complete(body).execute().code());
        }
    }

    @Test public void offlineSummaryIsBasedOnlyOnAvailableDays() {
        var day = new com.example.lab7.data.projection.DailyVolumePoint("2026-03-05", 320, 4);
        String empty = CoachModel.localAnswer("Таймаут.", Collections.emptyList());
        assertTrue(empty.contains("нет подходов"));
        String one = CoachModel.localAnswer("Таймаут.", Collections.singletonList(day));
        assertTrue(one.contains("320 кг · подходов 4"));
        assertFalse(one.contains("Изменение"));
        var prior = new com.example.lab7.data.projection.DailyVolumePoint("2026-03-02", 500, 5);
        assertTrue(CoachModel.localAnswer("Таймаут.", java.util.Arrays.asList(day, prior)).contains("-180 кг"));
    }

    @Test public void volumeChangeIsLatestMinusPrevious() {
        var newer = new com.example.lab7.data.projection.DailyVolumePoint("2026-01-03", 240, 1);
        var older = new com.example.lab7.data.projection.DailyVolumePoint("2026-01-01", 200, 1);
        assertTrue(CoachModel.summary(java.util.Arrays.asList(newer, older)).contains("+40 кг"));
        assertTrue(CoachModel.summary(java.util.Arrays.asList(older, newer)).contains("-40 кг"));
    }

    @Test public void eventUsesUtcAndReminder() {
        assertTrue(Planner.ics(0, "зал\r\nEND:VEVENT").contains("зал\\nEND:VEVENT"));
        String event = Planner.ics(0);
        assertTrue(event.contains("DTSTART:19700101T000000Z\r\nDTEND:19700101T010000Z"));
        assertTrue(event.contains("TRIGGER:-PT30M"));
        assertTrue(event.endsWith("END:VCALENDAR\r\n"));
    }
}
