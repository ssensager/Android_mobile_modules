package com.example.lab7.ui.main;

import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import com.example.lab7.R;
import com.example.lab7.data.projection.WorkoutSetWithEquipmentName;
import com.example.lab7.util.DateUtils;
import com.google.android.material.chip.Chip;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

final class AdvancedSearch {
    private final MainActivity screen;
    private final MainViewModel model;
    private final LinearLayout controls;
    private final LinearLayout strip;
    private final Chip dates, limits;
    private List<WorkoutSetWithEquipmentName> all, week;

    AdvancedSearch(MainActivity screen, MainViewModel model) {
        this.screen = screen;
        this.model = model;
        controls = screen.findViewById(R.id.advancedFilters);
        strip = screen.findViewById(R.id.recordsStrip);
        dates = chip("", this::chooseDates);
        limits = chip("", this::chooseLimits);
        chip("Сбросить", () -> screen.findViewById(R.id.btnResetFilters).performClick());
        update();
        Calendar monday = Calendar.getInstance();
        int days = (monday.get(Calendar.DAY_OF_WEEK) + 5) % 7;
        long start = DateUtils.getDaysAgoStartMs(days);
        model.records(0, Long.MAX_VALUE).observe(screen, rows -> { all = rows; render(); });
        model.records(start, DateUtils.getDaysAgoStartMs(days - 7)).observe(screen, rows -> {
            week = rows;
            render();
        });
        androidx.fragment.app.Fragment restored = screen.getSupportFragmentManager().findFragmentByTag("dateRange");
        if (restored instanceof MaterialDatePicker<?>) {
            bindPicker((MaterialDatePicker<?>) restored);
        }
    }

    private Chip chip(String text, Runnable click) {
        Chip chip = new Chip(screen);
        chip.setText(text);
        chip.setOnClickListener(v -> click.run());
        controls.addView(chip);
        return chip;
    }

    void update() {
        SimpleDateFormat fmt = new SimpleDateFormat("dd.MM.yy", Locale.getDefault());
        dates.setText(model.until == Long.MAX_VALUE ? "Даты" :
                fmt.format(new Date(model.from)) + " – " + fmt.format(new Date(model.until - 1)));
        String kg = model.minKg > 0 ? "от " + DateUtils.formatNumber(model.minKg) + " кг" : "";
        String reps = model.minReps > 0 ? "от " + model.minReps + " повт." : "";
        limits.setText(kg.isEmpty() && reps.isEmpty() ? "Вес и повторы" :
                (kg + " " + reps).trim());
    }

    private void chooseDates() {
        new MaterialAlertDialogBuilder(screen).setTitle("Дата подхода")
                .setItems(new String[]{"Сегодня", "С понедельника", "Последние 7 дней",
                        "Последние 30 дней", "Выбрать период", "Все даты"}, (dialog, index) -> {
                    if (index == 4) {
                        var builder = MaterialDatePicker.Builder.dateRangePicker().setTitleText("Период включительно");
                        if (model.until != Long.MAX_VALUE) builder.setSelection(
                                new androidx.core.util.Pair<>(asUtc(model.from), asUtc(model.until - 1)));
                        var picker = builder.build();
                        bindPicker(picker);
                        picker.show(screen.getSupportFragmentManager(), "dateRange");
                        return;
                    }
                    int days = switch (index) {
                        case 1 -> (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 5) % 7;
                        case 2 -> 6;
                        case 3 -> 29;
                        default -> 0;
                    };
                    model.filter(index == 5 ? 0 : DateUtils.getDaysAgoStartMs(days),
                            index == 5 ? Long.MAX_VALUE : DateUtils.getDaysAgoStartMs(-1),
                            model.minKg, model.minReps);
                    update();
                }).show();
    }

    private void bindPicker(MaterialDatePicker<?> picker) {
        picker.clearOnPositiveButtonClickListeners();
        picker.addOnPositiveButtonClickListener(selection -> {
            androidx.core.util.Pair<?, ?> pair = (androidx.core.util.Pair<?, ?>) selection;
            model.filter(localDate((Long) pair.first, 0), localDate((Long) pair.second, 1),
                    model.minKg, model.minReps);
            update();
        });
    }

    private static long asUtc(long local) {
        return local + TimeZone.getDefault().getOffset(local);
    }

    static long localDate(long utc, int extraDays) {
        Calendar selection = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        selection.setTimeInMillis(utc);
        Calendar local = Calendar.getInstance();
        local.clear();
        local.set(selection.get(Calendar.YEAR), selection.get(Calendar.MONTH), selection.get(Calendar.DATE));
        local.add(Calendar.DATE, extraDays);
        return local.getTimeInMillis();
    }

    private void chooseLimits() {
        LinearLayout form = new LinearLayout(screen);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), 0);
        EditText kg = new EditText(screen);
        kg.setHint("Вес от, кг");
        kg.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (model.minKg > 0) kg.setText(DateUtils.formatNumber(model.minKg));
        EditText reps = new EditText(screen);
        reps.setHint("Повторений от");
        reps.setInputType(InputType.TYPE_CLASS_NUMBER);
        if (model.minReps > 0) reps.setText(String.valueOf(model.minReps));
        form.addView(kg);
        form.addView(reps);
        AlertDialog dialog = new MaterialAlertDialogBuilder(screen).setTitle("Параметры подхода")
                .setView(form).setPositiveButton("Применить", null)
                .setNegativeButton("Отмена", null).setNeutralButton("Снять", (d,b) -> {
                    model.filter(model.from, model.until, 0, 0);
                    update();
                }).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            float weight;
            try {
                weight = kg.length() == 0 ? 0 : Float.parseFloat(kg.getText().toString().replace(',', '.'));
                if (!Float.isFinite(weight) || weight < 0) throw new NumberFormatException();
            } catch (NumberFormatException e) { kg.setError("Проверьте вес"); return; }
            int count;
            try {
                count = reps.length() == 0 ? 0 : Integer.parseInt(reps.getText().toString());
                if (count < 0) throw new NumberFormatException();
            } catch (NumberFormatException e) { reps.setError("Введите целое число"); return; }
            model.filter(model.from, model.until, weight, count);
            update();
            dialog.dismiss();
        });
    }

    private int dp(int value) {
        return Math.round(value * screen.getResources().getDisplayMetrics().density);
    }

    private static String record(List<WorkoutSetWithEquipmentName> rows, String group) {
        for (WorkoutSetWithEquipmentName row : rows) {
            if (group == null || group.equals(row.muscleGroup)) {
                return DateUtils.formatNumber(row.weightKg) + " кг × " + row.reps + " · " + row.equipmentName;
            }
        }
        return "Нет подходов";
    }

    private void render() {
        if (all == null || week == null) return;
        strip.removeAllViews();
        for (int group : new int[]{R.string.group_all, R.string.group_chest, R.string.group_back,
                R.string.group_legs, R.string.group_shoulders, R.string.group_arms}) {
            String name = group == R.string.group_all ? null : screen.getString(group);
            TextView card = new TextView(screen);
            card.setTag(name == null ? "" : name);
            card.setText((name == null ? "Все группы" : name) + " · рекорды\nЗа всё время: "
                    + record(all, name) + "\nС понедельника: " + record(week, name));
            card.setTextColor(screen.getColor(R.color.brand_on_primary_container));
            card.setBackgroundResource(R.drawable.bg_muscle_badge);
            card.setPadding(dp(12), dp(8), dp(12), dp(8));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(274), -2);
            params.setMargins(0, dp(6), dp(8), 0);
            strip.addView(card, params);
        }
        showGroup();
    }

    void showGroup() {
        strip.post(() -> {
            android.view.View selected = strip.findViewWithTag(model.getCurrentMuscleGroup());
            if (selected != null) {
                ((android.widget.HorizontalScrollView) strip.getParent()).smoothScrollTo(selected.getLeft(), 0);
            }
        });
    }
}
