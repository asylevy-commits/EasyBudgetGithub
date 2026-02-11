package com.nadav.easybudget.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Goal;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GoalsAdapter extends RecyclerView.Adapter<GoalsAdapter.VH> {

    public interface GoalActions {
        void onToggleDone(Goal g, boolean done);
        void onLongPressDelete(Goal g);

        // savings only
        void onDeposit(Goal g);
        void onWithdraw(Goal g);

        // budget only
        void onConfigureBudget(Goal g);
    }

    private final GoalActions actions;
    private final List<Goal> data = new ArrayList<>();

    public GoalsAdapter(GoalActions actions) {
        this.actions = actions;
    }

    public void setData(List<Goal> list) {
        data.clear();
        if (list != null) data.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_goal, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Goal g = data.get(position);

        String name = safe(g.getName(), "יעד");
        String type = (g.getType() == null || g.getType().trim().isEmpty())
                ? Goal.TYPE_SAVINGS : g.getType().trim();

        double target = g.getTargetAmount();
        double current = g.getCurrentAmount();

        boolean isSavings = Goal.TYPE_SAVINGS.equals(type);
        boolean isBudget  = Goal.TYPE_BUDGET.equals(type);

        // type badge
        if (isBudget) {
            h.tvType.setText("מגבלת הוצאה");
            h.tvType.setBackgroundColor(0xFFEFF6FF); // light blue-ish
        } else {
            h.tvType.setText("חיסכון");
            h.tvType.setBackgroundColor(0xFFEEF2FF); // light indigo-ish
        }

        int percent = 0;
        if (target > 0) percent = (int) Math.round((Math.max(0, current) / target) * 100);
        if (percent < 0) percent = 0;
        if (percent > 100) percent = 100;

        h.tvName.setText(name);

        // amounts line + status
        if (isBudget) {
            // current = spent, target = limit
            h.tvAmounts.setText("הוצאת ₪" + trim2(current) + " מתוך ₪" + trim2(target));
            double remaining = target - current;
            if (remaining >= 0) {
                h.tvStatus.setText("נשאר לך ₪" + trim2(remaining));
            } else {
                h.tvStatus.setText("חרגת ב־₪" + trim2(Math.abs(remaining)));
            }
        } else {
            // savings: current = saved, target = goal
            h.tvAmounts.setText("₪" + trim2(current) + " / ₪" + trim2(target));
            double remaining = target - current;
            if (remaining > 0) {
                h.tvStatus.setText("נשאר ₪" + trim2(remaining) + " ליעד");
            } else {
                h.tvStatus.setText("היעד הושג 🎉");
            }
        }

        h.progress.setProgress(percent);
        h.tvPercent.setText(percent + "%");

        if (g.getDeadline() > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", new Locale("he", "IL"));
            h.tvDeadline.setText("עד: " + sdf.format(g.getDeadline()));
        } else {
            h.tvDeadline.setText("עד: —");
        }

        // checkbox
        h.cbDone.setOnCheckedChangeListener(null);
        h.cbDone.setChecked(g.isDone());
        h.cbDone.setOnCheckedChangeListener((btn, isChecked) -> {
            if (actions != null) actions.onToggleDone(g, isChecked);
        });

        // actions visibility by type
        if (isBudget) {
            // hide deposit/withdraw, show configure
            h.btnAdd.setVisibility(View.GONE);
            h.btnWithdraw.setVisibility(View.GONE);
            h.btnConfigure.setVisibility(View.VISIBLE);

            h.btnConfigure.setOnClickListener(v -> {
                if (actions != null) actions.onConfigureBudget(g);
            });

            // avoid stale listeners
            h.btnAdd.setOnClickListener(null);
            h.btnWithdraw.setOnClickListener(null);

        } else {
            // savings
            h.btnConfigure.setVisibility(View.GONE);
            h.btnAdd.setVisibility(View.VISIBLE);
            h.btnWithdraw.setVisibility(View.VISIBLE);

            h.btnAdd.setOnClickListener(v -> {
                if (actions != null) actions.onDeposit(g);
            });

            h.btnWithdraw.setOnClickListener(v -> {
                if (actions != null) actions.onWithdraw(g);
            });

            h.btnConfigure.setOnClickListener(null);
        }

        h.itemView.setOnLongClickListener(v -> {
            if (actions != null) actions.onLongPressDelete(g);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return data.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvName, tvType, tvAmounts, tvPercent, tvDeadline, tvStatus;
        LinearProgressIndicator progress;
        MaterialCheckBox cbDone;
        MaterialButton btnAdd, btnWithdraw, btnConfigure;

        VH(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvGoalName);
            tvType = itemView.findViewById(R.id.tvGoalType);
            tvAmounts = itemView.findViewById(R.id.tvGoalAmounts);
            tvPercent = itemView.findViewById(R.id.tvGoalPercent);
            tvDeadline = itemView.findViewById(R.id.tvGoalDeadline);
            tvStatus = itemView.findViewById(R.id.tvGoalStatus);

            progress = itemView.findViewById(R.id.progress);
            cbDone = itemView.findViewById(R.id.cbDone);

            btnAdd = itemView.findViewById(R.id.btnAddMoney);
            btnWithdraw = itemView.findViewById(R.id.btnWithdraw);
            btnConfigure = itemView.findViewById(R.id.btnConfigureBudget);
        }
    }

    private String trim2(double v) {
        // לא שובר על 0.0 / 10.0
        String s = String.valueOf(v);
        int dot = s.indexOf('.');
        if (dot == -1) return s;
        int end = Math.min(s.length(), dot + 3);
        return s.substring(0, end);
    }

    private String safe(String s, String fallback) {
        if (s == null) return fallback;
        s = s.trim();
        return s.isEmpty() ? fallback : s;
    }
}
