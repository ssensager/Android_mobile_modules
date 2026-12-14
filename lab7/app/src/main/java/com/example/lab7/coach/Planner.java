package com.example.lab7.coach;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.provider.CalendarContract;
import android.widget.Toast;
import androidx.core.content.FileProvider;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.UUID;

public final class Planner {
    private static final String TITLE = "Тренировка в зале";
    private static final long HOUR = 3600000L;

    public static void show(Activity activity) {
        show(activity, "");
    }

    static void show(Activity activity, String note) {
        Calendar date = Calendar.getInstance();
        date.add(Calendar.DATE, 1);
        DatePickerDialog picker = new DatePickerDialog(activity, (view, year, month, day) ->
                new TimePickerDialog(activity, (clock, hour, minute) -> {
                    date.clear();
                    date.set(year, month, day, hour, minute);
                    long start = date.getTimeInMillis();
                    if (start <= System.currentTimeMillis()) {
                        Toast.makeText(activity, "Выберите время в будущем", Toast.LENGTH_LONG).show();
                        show(activity, note);
                        return;
                    }
                    preview(activity, start, note);
                }, 18, 0, true).show(),
                date.get(Calendar.YEAR), date.get(Calendar.MONTH), date.get(Calendar.DATE));
        picker.getDatePicker().setMinDate(System.currentTimeMillis());
        picker.show();
    }

    private static void preview(Activity activity, long start, String note) {
        String when = new SimpleDateFormat("EEEE, d MMMM · HH:mm", new Locale("ru")).format(new Date(start));
        String end = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(start + HOUR));
        new MaterialAlertDialogBuilder(activity)
                .setTitle(TITLE)
                .setMessage(when + " – " + end + "\nПродолжительность · 60 минут\n\n"
                        + (note.isEmpty() ? "" : "Заметка ИИ-тренера\n" + note + "\n\n")
                        + "В календаре проверьте напоминание перед сохранением. "
                        + "В файл ICS уже включено напоминание за 30 минут.")
                .setPositiveButton("Календарь", (dialog, button) -> {
                    Intent intent = new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
                            .putExtra(CalendarContract.Events.TITLE, TITLE)
                            .putExtra(CalendarContract.Events.DESCRIPTION, note)
                            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
                            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + HOUR)
                            .putExtra(CalendarContract.Events.HAS_ALARM, true);
                    try {
                        activity.startActivity(intent);
                    } catch (ActivityNotFoundException e) {
                        new MaterialAlertDialogBuilder(activity).setTitle("Календарь не найден")
                                .setMessage("Передайте файл ICS на устройство с календарём и импортируйте его.")
                                .setPositiveButton("Поделиться", (d, b) -> share(activity, start, note))
                                .setNegativeButton("Отмена", null).show();
                    }
                })
                .setNeutralButton("Файл ICS", (d, b) -> share(activity, start, note))
                .setNegativeButton("Отмена", null).show();
    }

    private static String join(String... lines) {
        return java.util.Arrays.stream(lines).collect(java.util.stream.Collectors.joining("\r\n"));
    }
    static String ics(long start) {
        return ics(start, "");
    }

    static String ics(long start, String note) {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US);
        fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
        return join("BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//Temp//Workout//RU",
                "BEGIN:VEVENT", "UID:" + UUID.randomUUID() + "@temp.local",
                "DTSTAMP:" + fmt.format(new Date()), "DTSTART:" + fmt.format(new Date(start)),
                "DTEND:" + fmt.format(new Date(start + HOUR)), "SUMMARY:" + TITLE,
                "DESCRIPTION:" + note.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;")
                        .replace("\r", "").replace("\n", "\\n"),
                "BEGIN:VALARM", "ACTION:DISPLAY", "TRIGGER:-PT30M", "DESCRIPTION:" + TITLE,
                "END:VALARM", "END:VEVENT", "END:VCALENDAR", "");
    }

    private static void share(Activity activity, long start, String note) {
        File file = new File(activity.getCacheDir(), "training-" + start + ".ics");
        try (FileOutputStream stream = new FileOutputStream(file)) {
            stream.write(ics(start, note).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            Toast.makeText(activity, "Не удалось записать файл", Toast.LENGTH_LONG).show();
            return;
        }
        Uri uri = FileProvider.getUriForFile(activity, activity.getPackageName() + ".fileprovider", file);
        Intent share = new Intent(Intent.ACTION_SEND).setType("text/calendar")
                .putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        activity.startActivity(Intent.createChooser(share, "Поделиться тренировкой"));
    }
}
