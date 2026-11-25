package com.example.lab5.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.lab5.R;
import com.example.lab5.data.MedicineRepository;
import com.example.lab5.data.entity.ActiveSubstance;
import com.example.lab5.data.entity.ConflictRule;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Простой экран управления справочником: позволяет добавить новое действующее вещество
 * и задать новую связь риска между двумя веществами прямо в базе Room.
 */
public class RulesManagerActivity extends AppCompatActivity {

    private MedicineRepository repository;

    private TextInputEditText etSubstanceName;
    private TextInputEditText etSubstanceDesc;
    private Spinner spinnerSubstanceA;
    private Spinner spinnerSubstanceB;
    private RadioGroup rgSeverity;
    private TextInputEditText etRuleTitle;
    private TextInputEditText etRuleRecommendation;
    private TextView tvCurrentRulesList;

    private List<ActiveSubstance> substances = Collections.emptyList();
    private List<ConflictRule> rules = Collections.emptyList();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rules_manager);

        repository = new MedicineRepository(this);

        View root = findViewById(R.id.rulesRoot);
        MaterialToolbar toolbar = findViewById(R.id.toolbarRules);
        View scrollRules = findViewById(R.id.scrollRules);

        int baseBottom = scrollRules.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            toolbar.setPadding(bars.left, bars.top, bars.right, 0);
            scrollRules.setPadding(
                    scrollRules.getPaddingLeft(),
                    scrollRules.getPaddingTop(),
                    scrollRules.getPaddingRight(),
                    baseBottom + bars.bottom
            );
            return insets;
        });

        toolbar.setNavigationOnClickListener(v -> finish());

        etSubstanceName = findViewById(R.id.etSubstanceName);
        etSubstanceDesc = findViewById(R.id.etSubstanceDesc);
        spinnerSubstanceA = findViewById(R.id.spinnerSubstanceA);
        spinnerSubstanceB = findViewById(R.id.spinnerSubstanceB);
        rgSeverity = findViewById(R.id.rgSeverity);
        etRuleTitle = findViewById(R.id.etRuleTitle);
        etRuleRecommendation = findViewById(R.id.etRuleRecommendation);
        tvCurrentRulesList = findViewById(R.id.tvCurrentRulesList);

        findViewById(R.id.btnAddSubstance).setOnClickListener(v -> saveSubstance());
        findViewById(R.id.btnAddRule).setOnClickListener(v -> saveConflictRule());

        repository.getAllSubstances().observe(this, list -> {
            substances = list != null ? list : Collections.emptyList();
            refreshSpinners();
            renderRulesList();
        });

        repository.getAllConflictRules().observe(this, list -> {
            rules = list != null ? list : Collections.emptyList();
            renderRulesList();
        });
    }

    private void refreshSpinners() {
        List<ActiveSubstance> items = new ArrayList<>(substances);
        ArrayAdapter<ActiveSubstance> adapterA = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                items
        );
        adapterA.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerSubstanceA.setAdapter(adapterA);

        ArrayAdapter<ActiveSubstance> adapterB = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                items
        );
        adapterB.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerSubstanceB.setAdapter(adapterB);

        if (items.size() > 1) {
            spinnerSubstanceB.setSelection(1);
        }
    }

    private void saveSubstance() {
        String name = textOf(etSubstanceName);
        String desc = textOf(etSubstanceDesc);
        if (name.isEmpty()) {
            Toast.makeText(this, R.string.error_new_substance_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        for (ActiveSubstance existing : substances) {
            if (existing.name.equalsIgnoreCase(name)) {
                Toast.makeText(this, R.string.error_substance_exists, Toast.LENGTH_SHORT).show();
                return;
            }
        }
        String finalDesc = desc.isEmpty() ? getString(R.string.default_substance_desc) : desc;
        repository.insertSubstance(new ActiveSubstance(name, finalDesc), id -> runOnUiThread(() -> {
            etSubstanceName.setText("");
            etSubstanceDesc.setText("");
            Toast.makeText(this, getString(R.string.toast_substance_added, name), Toast.LENGTH_SHORT).show();
        }));
    }

    private void saveConflictRule() {
        if (substances.size() < 2) {
            Toast.makeText(this, R.string.error_need_two_substances, Toast.LENGTH_SHORT).show();
            return;
        }
        Object selA = spinnerSubstanceA.getSelectedItem();
        Object selB = spinnerSubstanceB.getSelectedItem();
        if (!(selA instanceof ActiveSubstance) || !(selB instanceof ActiveSubstance)) {
            return;
        }
        ActiveSubstance subA = (ActiveSubstance) selA;
        ActiveSubstance subB = (ActiveSubstance) selB;
        if (subA.id == subB.id) {
            Toast.makeText(this, R.string.error_same_substances, Toast.LENGTH_SHORT).show();
            return;
        }
        String title = textOf(etRuleTitle);
        if (title.isEmpty()) {
            Toast.makeText(this, R.string.error_rule_title_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        String rec = textOf(etRuleRecommendation);
        if (rec.isEmpty()) {
            rec = getString(R.string.default_rule_recommendation);
        }

        String severity = ConflictRule.SEVERITY_HIGH;
        int checkedId = rgSeverity.getCheckedRadioButtonId();
        if (checkedId == R.id.rbRiskMedium) {
            severity = ConflictRule.SEVERITY_MEDIUM;
        } else if (checkedId == R.id.rbRiskLow) {
            severity = ConflictRule.SEVERITY_LOW;
        }

        ConflictRule rule = new ConflictRule(subA.id, subB.id, severity, title, rec);
        repository.insertConflictRule(rule, id -> runOnUiThread(() -> {
            etRuleTitle.setText("");
            etRuleRecommendation.setText("");
            Toast.makeText(this, R.string.toast_rule_added, Toast.LENGTH_SHORT).show();
        }));
    }

    private void renderRulesList() {
        Map<Integer, String> names = new HashMap<>();
        for (ActiveSubstance sub : substances) {
            names.put(sub.id, sub.name);
        }
        if (rules.isEmpty()) {
            tvCurrentRulesList.setText(R.string.rules_list_empty);
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < rules.size(); i++) {
            ConflictRule r = rules.get(i);
            if (i > 0) {
                sb.append("\n\n");
            }
            String subA = names.getOrDefault(r.substanceAId, "#" + r.substanceAId);
            String subB = names.getOrDefault(r.substanceBId, "#" + r.substanceBId);
            String lvl = ConflictUiHelper.severityLabel(this, r.severity);
            sb.append("[").append(lvl).append("] ")
                    .append(subA).append(" + ").append(subB)
                    .append("\n").append(r.title)
                    .append("\n").append(r.recommendation);
        }
        tvCurrentRulesList.setText(sb.toString());
    }

    private static String textOf(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }
}
