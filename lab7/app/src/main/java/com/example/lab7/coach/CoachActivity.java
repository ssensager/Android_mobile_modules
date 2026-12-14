package com.example.lab7.coach;

import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.lab7.R;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;

public class CoachActivity extends AppCompatActivity {
    private CoachModel model;
    private EditText question;
    private final ChatAdapter chat = new ChatAdapter();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_coach);
        model = new ViewModelProvider(this).get(CoachModel.class);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.coachRoot), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            int margin = Math.max(0, (getResources().getDisplayMetrics().widthPixels - dp(720)) / 2);
            root.setPadding(margin + bars.left, bars.top, margin + bars.right, bars.bottom);
            return insets;
        });
        MaterialToolbar bar = findViewById(R.id.coachBar);
        bar.setNavigationOnClickListener(v -> finish());
        bar.getMenu().add("Запланировать тренировку").setOnMenuItemClickListener(item -> {
            Planner.show(this);
            return true;
        });
        bar.getMenu().add("Очистить диалог").setOnMenuItemClickListener(item -> {
            if (Boolean.TRUE.equals(model.loading.getValue())) {
                android.widget.Toast.makeText(this, "Дождитесь ответа тренера", android.widget.Toast.LENGTH_SHORT).show();
                return true;
            }
            new MaterialAlertDialogBuilder(this).setTitle("Удалить переписку?")
                    .setMessage("Тренировки останутся в дневнике.")
                    .setNegativeButton("Отмена", null)
                    .setPositiveButton("Удалить", (d,b) -> model.clearHistory()).show();
            return true;
        });
        RecyclerView list = findViewById(R.id.dialogList);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(chat);
        question = findViewById(R.id.question);
        findViewById(R.id.sendQuestion).setOnClickListener(v -> {
            String text = question.getText().toString().trim();
            if (text.isEmpty()) question.setError("Введите вопрос");
            else model.send(text);
        });
        findViewById(R.id.retry).setOnClickListener(v -> model.send(model.pending));
        model.days.observe(this, days -> chat.notifyItemChanged(0));
        model.history.observe(this, turns -> {
            chat.rows = turns;
            chat.notifyDataSetChanged();
            if (!turns.isEmpty()) {
                ((LinearLayoutManager) list.getLayoutManager()).scrollToPositionWithOffset(turns.size(), 0);
            }
        });
        model.loading.observe(this, busy -> {
            render();
            chat.notifyItemRangeChanged(1, chat.rows.size());
            if (!busy && model.pending != null && "".equals(model.error.getValue())) {
                if (question.getText().toString().trim().equals(model.pending)) question.setText("");
                model.pending = null;
            }
        });
        model.error.observe(this, ignored -> render());
    }

    private void render() {
        boolean busy = Boolean.TRUE.equals(model.loading.getValue());
        String error = model.error.getValue();
        boolean failed = error != null && !error.isEmpty();
        findViewById(R.id.statusRow).setVisibility(busy || failed ? View.VISIBLE : View.GONE);
        findViewById(R.id.progress).setVisibility(busy ? View.VISIBLE : View.GONE);
        findViewById(R.id.retry).setVisibility(!busy && failed ? View.VISIBLE : View.GONE);
        findViewById(R.id.sendQuestion).setEnabled(!busy);
        question.setEnabled(!busy);
        TextView status = findViewById(R.id.status);
        status.setText(busy ? "Анализирую подходы…" : error);
        status.setTextColor(getColor(busy ? R.color.brand_primary : R.color.danger_text));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private class ChatAdapter extends RecyclerView.Adapter<Row> {
        List<Turn> rows = new ArrayList<>();
        @Override public int getItemCount() { return rows.size() + 1; }
        @NonNull @Override public Row onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            LinearLayout box = new LinearLayout(parent.getContext());
            box.setOrientation(LinearLayout.VERTICAL);
            box.setLayoutParams(new RecyclerView.LayoutParams(-1, -2));
            return new Row(box);
        }
        @Override public void onBindViewHolder(@NonNull Row holder, int position) {
            LinearLayout box = (LinearLayout) holder.itemView;
            box.removeAllViews();
            if (position == 0) {
                bubble(box, "Дневник · последние занятия", CoachModel.summary(model.days.getValue()), false);
                bubble(box, "Что увидит тренер",
                        "Сводку нагрузки, до 16 подходов и до 4 пар сообщений. Не вводите личные данные.", false);
                if (!rows.isEmpty()) return;
                for (String prompt : new String[]{"Как менялась моя нагрузка?", "Как улучшить технику жима лёжа?"}) {
                    MaterialButton button = new MaterialButton(CoachActivity.this, null,
                            com.google.android.material.R.attr.materialButtonOutlinedStyle);
                    button.setText(prompt);
                    button.setOnClickListener(v -> {
                        if (question.isEnabled()) {
                            question.setText(prompt);
                            question.setSelection(prompt.length());
                        }
                    });
                    box.addView(button);
                }
            } else {
                Turn turn = rows.get(position - 1);
                bubble(box, "Вы", turn.question, true);
                bubble(box, turn.offline ? "Дневник · без ИИ" : "ИИ-тренер", turn.answer, false);
                MaterialButton plan = new MaterialButton(CoachActivity.this, null,
                        com.google.android.material.R.attr.materialButtonOutlinedStyle);
                if (turn.offline) {
                    plan.setText("Повторить запрос к модели");
                    plan.setEnabled(!Boolean.TRUE.equals(model.loading.getValue()));
                    plan.setOnClickListener(v -> model.retry(turn));
                } else {
                    plan.setText("В календарь с рекомендацией");
                    plan.setOnClickListener(v -> Planner.show(CoachActivity.this, turn.answer));
                }
                box.addView(plan);
            }
        }

        private void bubble(LinearLayout box, String label, String content, boolean user) {
            MaterialCardView card = new MaterialCardView(CoachActivity.this);
            card.setCardElevation(0);
            card.setStrokeWidth(0);
            card.setRadius(dp(20));
            card.setCardBackgroundColor(getColor(user ? R.color.brand_primary_container : R.color.surface_card));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.setMargins(user ? dp(34) : 0, dp(8), user ? 0 : dp(16), dp(6));
            TextView text = new TextView(CoachActivity.this);
            text.setTextColor(getColor(user ? R.color.brand_on_primary_container : R.color.text_primary));
            text.setTextSize(16);
            text.setLineSpacing(dp(3), 1f);
            text.setPadding(dp(18), dp(16), dp(18), dp(16));
            text.setTextIsSelectable(true);
            android.text.SpannableString message = new android.text.SpannableString(label + "\n" + content);
            message.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, label.length(), 0);
            text.setText(message);
            card.addView(text);
            box.addView(card, params);
        }
    }

    private static class Row extends RecyclerView.ViewHolder {
        Row(View v) { super(v); }
    }
}
