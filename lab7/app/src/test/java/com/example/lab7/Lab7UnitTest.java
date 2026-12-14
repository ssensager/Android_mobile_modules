package com.example.lab7;

import com.example.lab7.data.entity.WorkoutSet;
import com.example.lab7.data.projection.WorkoutSetWithEquipmentName;
import com.example.lab7.util.CsvExporter;
import com.example.lab7.util.DateUtils;
import com.example.lab7.util.PrDetector;
import com.example.lab7.util.TestDataGenerator;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Модульные тесты ключевой логики: определение нового личного рекорда,
 * формирование CSV-файла и расчёт границы дат для автоочистки.
 */
public class Lab7UnitTest {
    @Test
    public void weeksStartMondayAcrossNewYear() {
        java.util.Calendar sunday = new java.util.GregorianCalendar(2026, 0, 4, 12, 0);
        assertEquals("2025-12-29", DateUtils.weekKeys(sunday.getTimeInMillis()).get(6));
        sunday.add(java.util.Calendar.DATE, 1);
        assertEquals("2026-01-05", DateUtils.weekKeys(sunday.getTimeInMillis()).get(6));
    }


    @Test
    public void prDetector_detectsHigherWeightAsNewRecord() {
        assertTrue(PrDetector.isNewRecord(80f, 85f));
        assertEquals(5f, PrDetector.getImprovementKg(80f, 85f), 0.001f);
    }

    @Test
    public void prDetector_doesNotFlagEqualOrLowerWeightAsRecord() {
        assertFalse(PrDetector.isNewRecord(80f, 80f));
        assertFalse(PrDetector.isNewRecord(80f, 75f));
        assertFalse(PrDetector.isNewRecord(80f, 0f));
        assertEquals(0f, PrDetector.getImprovementKg(80f, 75f), 0.001f);
    }

    @Test
    public void prDetector_treatsFirstPositiveSetAsInitialRecord() {
        assertTrue(PrDetector.isNewRecord(null, 40f));
        assertTrue(PrDetector.isNewRecord(0f, 40f));
        assertEquals(0f, PrDetector.getImprovementKg(null, 40f), 0.001f);
    }

    @Test
    public void csvExporter_buildsUtf8BomHeaderAndCalculatedVolume() {
        WorkoutSetWithEquipmentName row1 = new WorkoutSetWithEquipmentName(
                1, 1, 82.5f, 8, 1_700_000_000_000L, "Жим штанги лёжа", "Грудь"
        );
        WorkoutSetWithEquipmentName row2 = new WorkoutSetWithEquipmentName(
                2, 2, 100f, 5, 1_700_003_600_000L, "Присед; \"глубокий\"", "Ноги"
        );

        String csv = CsvExporter.buildCsvContent(Arrays.asList(row1, row2));

        assertTrue("В начале файла должен быть UTF-8 BOM для Excel", csv.startsWith(CsvExporter.UTF8_BOM));
        assertTrue(csv.contains("Дата;Тренажёр;Группа мышц;Вес (кг);Повторения;Объём\r\n"));
        assertTrue(csv.contains(";Жим штанги лёжа;Грудь;82.5;8;660\r\n"));
        assertTrue(csv.contains(";\"Присед; \"\"глубокий\"\"\";Ноги;100;5;500\r\n"));
    }

    @Test
    public void csvExporter_handlesEmptyHistoryGracefully() {
        String csv = CsvExporter.buildCsvContent(Collections.emptyList());
        assertEquals(
                CsvExporter.UTF8_BOM + "Дата;Тренажёр;Группа мышц;Вес (кг);Повторения;Объём\r\n",
                csv
        );
    }

    @Test
    public void dateUtils_calculatesCleanupCutoffCorrectly() {
        long nowMs = 1_760_000_000_000L;
        long cutoff30 = DateUtils.calculateCutoffMs(nowMs, 30);
        long cutoff7 = DateUtils.calculateCutoffMs(nowMs, 7);

        assertEquals(nowMs - TimeUnit.DAYS.toMillis(30), cutoff30);
        assertEquals(nowMs - TimeUnit.DAYS.toMillis(7), cutoff7);
        assertTrue("Порог 7 дней должен быть свежее порога 30 дней", cutoff7 > cutoff30);
    }

    @Test
    public void dateUtils_clampsNonPositiveRetentionToOneDay() {
        long nowMs = 1_760_000_000_000L;
        assertEquals(nowMs - TimeUnit.DAYS.toMillis(1), DateUtils.calculateCutoffMs(nowMs, 0));
        assertEquals(nowMs - TimeUnit.DAYS.toMillis(1), DateUtils.calculateCutoffMs(nowMs, -10));
    }

    @Test
    public void dateUtils_formatsCompactVolumeAndDayShort() {
        assertEquals("850", DateUtils.formatCompactVolume(850f));
        assertEquals("2.4т", DateUtils.formatCompactVolume(2400f));
        assertEquals("24.11", DateUtils.formatDayShort("2026-11-24"));
    }

    @Test
    public void testDataGenerator_createsMoreThanTenThousandValidSets() {
        long nowMs = System.currentTimeMillis();
        List<Integer> eqIds = Arrays.asList(1, 2, 3, 4, 5, 6);
        List<WorkoutSet> sets = TestDataGenerator.generateSets(
                eqIds,
                TestDataGenerator.DEFAULT_TEST_SETS_COUNT,
                nowMs
        );

        assertTrue("Должно быть больше 10 000 записей", sets.size() > 10_000);
        assertEquals(TestDataGenerator.DEFAULT_TEST_SETS_COUNT, sets.size());

        long startOfToday = DateUtils.getStartOfTodayMs();
        long cutoff30Days = DateUtils.calculateCutoffMs(nowMs, 30);
        int todayCount = 0;
        int oldCount = 0;
        for (WorkoutSet set : sets) {
            assertTrue(set.weightKg > 0f);
            assertTrue(set.reps > 0);
            assertTrue(eqIds.contains(set.equipmentId));
            if (set.dateMs >= startOfToday) {
                todayCount++;
            }
            if (set.dateMs < cutoff30Days) {
                oldCount++;
            }
        }
        assertTrue("Должны быть подходы за сегодня для сводки", todayCount > 0);
        assertTrue("Должны быть старые подходы старше 30 дней для проверки автоочистки", oldCount > 1000);
    }
}
