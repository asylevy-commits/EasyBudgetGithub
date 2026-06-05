package com.nadav.easybudget.adapters;

import android.graphics.drawable.GradientDrawable;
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

/**
 * Premium single-column adapter for the "Expenses by Category" section.
 * Each row is a white card (item_category_card.xml) with:
 *   • a coloured circular avatar showing the first letter of the category
 *   • category name + linear progress bar
 *   • spent / budget amounts + percentage
 *
 * Uses {@link CategoryTotalsAdapter.CategoryRow} as the shared data model.
 */
public class CategoryRingsAdapter
        extends RecyclerView.Adapter<CategoryRingsAdapter.VH> {

    // Cycling palette for the avatar circles
    private static final int[] COLORS = {
        0xFF4F46E5, 0xFF7C3AED, 0xFF0EA5E9, 0xFF10B981,
        0xFFF59E0B, 0xFFEF4444, 0xFFEC4899, 0xFF06B6D4,
        0xFF84CC16, 0xFFF97316
    };

    private final List<CategoryTotalsAdapter.CategoryRow> rows = new ArrayList<>();

    public void setRows(List<CategoryTotalsAdapter.CategoryRow> newRows) {
        rows.clear();
        if (newRows != null) rows.addAll(newRows);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_category_card, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        CategoryTotalsAdapter.CategoryRow r = rows.get(position);

        // ── Avatar circle ────────────────────────────────────────────────────
        int color = COLORS[position % COLORS.length];
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        // Pastel background: 15% opacity of the accent colour
        circle.setColor((color & 0x00FFFFFF) | 0x26000000);
        h.tvCatIcon.setBackground(circle);
        h.tvCatIcon.setTextColor(color);

        String firstLetter = (r.category != null && !r.category.isEmpty())
                ? String.valueOf(r.category.charAt(0)).toUpperCase()
                : "?";
        h.tvCatIcon.setText(firstLetter);

        // ── Name ─────────────────────────────────────────────────────────────
        h.tvCatName.setText(r.category);

        // ── Amount (spent / budget) ───────────────────────────────────────────
        boolean overBudget = r.budget > 0 && r.spent > r.budget;
        if (r.budget > 0) {
            h.tvCatAmount.setText("₪" + fmt(r.spent) + " / ₪" + fmt(r.budget));
        } else {
            h.tvCatAmount.setText("₪" + fmt(r.spent));
        }

        // ── Percentage ───────────────────────────────────────────────────────
        h.tvCatPercent.setText(r.percent + "%");

        // ── Progress bar ─────────────────────────────────────────────────────
        h.catProgress.setMax(100);
        h.catProgress.setProgress(r.percent);

        // Over-budget → red; otherwise use the accent colour for this row
        int indicatorColor = overBudget ? 0xFFEF4444 : color;
        h.catProgress.setIndicatorColor(indicatorColor);
        if (overBudget) {
            h.tvCatPercent.setTextColor(0xFFEF4444);
            h.tvCatAmount.setTextColor(0xFFEF4444);
        } else {
            h.tvCatPercent.setTextColor(0xFF6B7280);  // gray_500
            h.tvCatAmount.setTextColor(0xFF1E293B);   // slate_900
        }
    }

    @Override
    public int getItemCount() { return rows.size(); }

    // ─── ViewHolder ──────────────────────────────────────────────────────────

    static class VH extends RecyclerView.ViewHolder {
        TextView                tvCatIcon, tvCatName, tvCatAmount, tvCatPercent;
        LinearProgressIndicator catProgress;

        VH(@NonNull View itemView) {
            super(itemView);
            tvCatIcon    = itemView.findViewById(R.id.tvCatIcon);
            tvCatName    = itemView.findViewById(R.id.tvCatName);
            tvCatAmount  = itemView.findViewById(R.id.tvCatAmount);
            tvCatPercent = itemView.findViewById(R.id.tvCatPercent);
            catProgress  = itemView.findViewById(R.id.catProgress);
        }
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    private String fmt(double v) {
        return (v == (long) v) ? String.valueOf((long) v)
                               : String.format("%.0f", v);
    }
}
