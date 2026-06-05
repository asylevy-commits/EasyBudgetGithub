package com.nadav.easybudget.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.nadav.easybudget.R;

import java.util.ArrayList;
import java.util.List;

public class CategoryTotalsAdapter extends RecyclerView.Adapter<CategoryTotalsAdapter.VH> {

    // ─── Data model ──────────────────────────────────────────────────────────

    public static class CategoryRow {
        public final String category;
        public final double spent;
        public final double budget;  // 0 = no budget set
        public final int    percent; // 0-100 (based on budget if set, else % of total)

        /**
         * Alias for {@link #spent} — kept so that existing callers using
         * {@code r.amount} continue to compile without any changes.
         */
        public final double amount;

        public CategoryRow(String category, double spent, double budget, int percent) {
            this.category = category;
            this.spent    = spent;
            this.budget   = budget;
            this.percent  = percent;
            this.amount   = spent;   // alias
        }

        /** Backward-compatible constructor for callers that don't have a budget value. */
        public CategoryRow(String cat, double sum, int percent) {
            this.category = cat;
            this.spent    = sum;
            this.budget   = 0;
            this.percent  = percent;
            this.amount   = sum;     // alias
        }
    }

    // ─── Adapter ─────────────────────────────────────────────────────────────

    private final List<CategoryRow> rows = new ArrayList<>();

    public void setRows(List<CategoryRow> newRows) {
        rows.clear();
        if (newRows != null) rows.addAll(newRows);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_category_total, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        CategoryRow r = rows.get(position);

        h.tvCategory.setText(r.category);

        // Amount: "₪spent / ₪budget" when budget is set, otherwise just "₪spent"
        if (r.budget > 0) {
            h.tvAmount.setText("₪" + fmt(r.spent) + " / ₪" + fmt(r.budget));
        } else {
            h.tvAmount.setText("₪" + fmt(r.spent));
        }

        h.progress.setProgress(r.percent);
        h.tvPercent.setText(r.percent + "%");

        // Red when over budget, blue otherwise
        boolean overBudget = r.budget > 0 && r.spent > r.budget;
        h.progress.setIndicatorColor(overBudget ? 0xFFEF4444 : 0xFF3B82F6);
        h.tvPercent.setTextColor(overBudget ? 0xFFEF4444 : 0xFF6B7280);
    }

    @Override
    public int getItemCount() { return rows.size(); }

    // ─── ViewHolder ──────────────────────────────────────────────────────────

    static class VH extends RecyclerView.ViewHolder {
        TextView tvCategory, tvAmount, tvPercent;
        LinearProgressIndicator progress;

        VH(@NonNull View itemView) {
            super(itemView);
            tvCategory = itemView.findViewById(R.id.tvCategory);
            tvAmount   = itemView.findViewById(R.id.tvAmount);
            tvPercent  = itemView.findViewById(R.id.tvPercent);
            progress   = itemView.findViewById(R.id.progress);
        }
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    /** Formats as integer when there is no fractional part. */
    private String fmt(double v) {
        return (v == (long) v) ? String.valueOf((long) v)
                               : String.format("%.0f", v);
    }
}
