package com.example.lab6.util;

import com.example.lab6.data.entity.Equipment;
import com.example.lab6.data.entity.WorkoutSet;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

/**
 * Генератор большого объёма тестовых данных (> 10 000 записей) для проверки
 * производительности SQL-запросов, поиска, фильтрации и автоочистки.
 */
public final class TestDataGenerator {

    public static final int DEFAULT_TEST_SETS_COUNT = 10_500;

    private static final long DAY_MS = TimeUnit.DAYS.toMillis(1);
    private static final long HOUR_MS = TimeUnit.HOURS.toMillis(1);
    private static final long MINUTE_MS = TimeUnit.MINUTES.toMillis(1);

    public static class EquipmentTemplate {
        public final String name;
        public final String muscleGroup;
        public final String notes;

        public EquipmentTemplate(String name, String muscleGroup, String notes) {
            this.name = name;
            this.muscleGroup = muscleGroup;
            this.notes = notes;
        }
    }

    private TestDataGenerator() {
    }

    /**
     * Набор из 15 тренажёров по всем 5 группам мышц, чтобы фильтры и поиск проверялись наглядно.
     */
    public static List<EquipmentTemplate> getDefaultEquipmentTemplates() {
        return Arrays.asList(
                new EquipmentTemplate("Жим штанги лёжа", "Грудь", "Хват чуть шире плеч, пауза в нижней точке 1 сек."),
                new EquipmentTemplate("Сведение рук в кроссовере", "Грудь", "Локти слегка согнуты, плавное растяжение."),
                new EquipmentTemplate("Жим гантелей на наклонной скамье", "Грудь", "Угол скамьи 30 градусов, без сведения вверху."),
                new EquipmentTemplate("Тяга верхнего блока", "Спина", "Сведение лопаток внизу, без рывков корпусом."),
                new EquipmentTemplate("Тяга штанги в наклоне", "Спина", "Спина ровная, тяга к нижней части живота."),
                new EquipmentTemplate("Подтягивания широким хватом", "Спина", "Подбородок выше перекладины, плавный спуск."),
                new EquipmentTemplate("Приседания со штангой", "Ноги", "Глубина ниже параллели, спина ровная."),
                new EquipmentTemplate("Жим ногами в тренажёре", "Ноги", "Не выпрямлять колени до конца в верхней точке."),
                new EquipmentTemplate("Румынская тяга с гантелями", "Ноги", "Лёгкий сгиб в коленях, акцент на бицепс бедра."),
                new EquipmentTemplate("Жим гантелей сидя", "Плечи", "Спинка скамьи под углом 80 градусов."),
                new EquipmentTemplate("Махи гантелями в стороны", "Плечи", "Подъём до уровня плеч, без инерции."),
                new EquipmentTemplate("Тяга штанги к подбородку", "Плечи", "Локти ведут движение выше кистей."),
                new EquipmentTemplate("Подъём штанги на бицепс", "Руки", "EZ-гриф, локти прижаты к корпусу."),
                new EquipmentTemplate("Французский жим лёжа", "Руки", "Фиксированные плечи, плавное опускание ко лбу."),
                new EquipmentTemplate("Разгибание рук на верхнем блоке", "Руки", "Канатная рукоять, фиксация в нижней точке.")
        );
    }

    public static Equipment toEquipment(EquipmentTemplate template, long createdAt) {
        return new Equipment(template.name, template.muscleGroup, template.notes, null, createdAt);
    }

    /**
     * Генерирую заданное количество подходов:
     * часть за сегодня (для KPI), часть за последние 7 дней (для графика),
     * а основную массу — за 7..180 дней назад (для нагрузочного теста и автоочистки).
     */
    public static List<WorkoutSet> generateSets(List<Integer> equipmentIds, int count, long nowMs) {
        List<WorkoutSet> result = new ArrayList<>(Math.max(0, count));
        if (equipmentIds == null || equipmentIds.isEmpty() || count <= 0) {
            return result;
        }

        Random random = new Random(42L + nowMs % 10_000L);
        int eqCount = equipmentIds.size();

        int todayQuota = Math.min(40, count);
        int weekQuota = Math.min(500, Math.max(0, count - todayQuota));

        for (int i = 0; i < count; i++) {
            int equipmentId = equipmentIds.get(i % eqCount);
            long dateMs;

            if (i < todayQuota) {
                // Распределяю подходы по сегодняшнему дню (в пределах последних нескольких часов)
                long startOfToday = DateUtils.getStartOfTodayMs();
                long span = Math.max(MINUTE_MS, nowMs - startOfToday);
                long offset = (long) (random.nextDouble() * span);
                dateMs = Math.min(nowMs, startOfToday + offset);
            } else if (i < todayQuota + weekQuota) {
                // Последние 1..6 дней назад
                int daysAgo = 1 + random.nextInt(6);
                long jitter = random.nextInt(12) * HOUR_MS + random.nextInt(60) * MINUTE_MS;
                dateMs = Math.max(0L, nowMs - daysAgo * DAY_MS - jitter);
            } else {
                // Архив от 7 до 180 дней назад
                int daysAgo = 7 + random.nextInt(174);
                long jitter = random.nextInt(24) * HOUR_MS + random.nextInt(60) * MINUTE_MS;
                dateMs = Math.max(0L, nowMs - daysAgo * DAY_MS - jitter);
            }

            // Шаг веса 2.5 кг от 15 до 135 кг
            float weightKg = 15f + random.nextInt(49) * 2.5f;
            int reps = 4 + random.nextInt(12);

            result.add(new WorkoutSet(equipmentId, weightKg, reps, dateMs));
        }
        return result;
    }
}
