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
        void onDeposit(Goal g);
        void onWithdraw(Goal g);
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

        String name = (g.getName() == null || g.getName().trim().isEmpty()) ? "יעד" : g.getName();
        double target = g.getTargetAmount();
        double current = g.getCurrentAmount(); // כאן אנחנו נעדכן מה-goals.java לפי הכנסות/הוצאות

        int percent = 0;
        if (target > 0) percent = (int) Math.round((current / target) * 100);
        if (percent < 0) percent = 0;
        if (percent > 100) percent = 100;

        h.tvName.setText(name);
        h.tvAmounts.setText("₪" + trim2(current) + " / ₪" + trim2(target));
        h.progress.setProgress(percent);
        h.tvPercent.setText(percent + "%");

        if (g.getDeadline() > 0) {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", new Locale("he", "IL"));
            h.tvDeadline.setText("עד: " + sdf.format(g.getDeadline()));
        } else {
            h.tvDeadline.setText("עד: —");
        }

        h.cbDone.setOnCheckedChangeListener(null);
        h.cbDone.setChecked(g.isDone());
        h.cbDone.setOnCheckedChangeListener((btn, isChecked) -> {
            if (actions != null) actions.onToggleDone(g, isChecked);
        });

        h.btnAdd.setOnClickListener(v -> {
            if (actions != null) actions.onDeposit(g);
        });

        h.btnWithdraw.setOnClickListener(v -> {
            if (actions != null) actions.onWithdraw(g);
        });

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
        TextView tvName, tvAmounts, tvPercent, tvDeadline;
        LinearProgressIndicator progress;
        MaterialCheckBox cbDone;
        MaterialButton btnAdd, btnWithdraw;

        VH(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvGoalName);
            tvAmounts = itemView.findViewById(R.id.tvGoalAmounts);
            tvPercent = itemView.findViewById(R.id.tvGoalPercent);
            tvDeadline = itemView.findViewById(R.id.tvGoalDeadline);
            progress = itemView.findViewById(R.id.progress);
            cbDone = itemView.findViewById(R.id.cbDone);
            btnAdd = itemView.findViewById(R.id.btnAddMoney);
            btnWithdraw = itemView.findViewById(R.id.btnWithdraw);
        }
    }

    private String trim2(double v) {
        String s = String.valueOf(v);
        int dot = s.indexOf('.');
        if (dot == -1) return s;
        int end = Math.min(s.length(), dot + 3);
        return s.substring(0, end);
    }
}
