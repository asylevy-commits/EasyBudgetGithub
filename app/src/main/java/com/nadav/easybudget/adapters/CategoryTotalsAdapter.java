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

    public static class CategoryRow {
        public final String category;
        public final double amount;
        public final int percent; // 0-100

        public CategoryRow(String category, double amount, int percent) {
            this.category = category;
            this.amount = amount;
            this.percent = percent;
        }
    }

    private final List<CategoryRow> rows = new ArrayList<>();

    public void setRows(List<CategoryRow> newRows) {
        rows.clear();
        if (newRows != null) rows.addAll(newRows);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_category_total, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        CategoryRow r = rows.get(position);
        h.tvCategory.setText(r.category);
        h.tvAmount.setText("₪" + trim2(r.amount));
        h.progress.setProgress(r.percent);
        h.tvPercent.setText(r.percent + "%");
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvCategory, tvAmount, tvPercent;
        LinearProgressIndicator progress;

        VH(@NonNull View itemView) {
            super(itemView);
            tvCategory = itemView.findViewById(R.id.tvCategory);
            tvAmount = itemView.findViewById(R.id.tvAmount);
            tvPercent = itemView.findViewById(R.id.tvPercent);
            progress = itemView.findViewById(R.id.progress);
        }
    }

    private String trim2(double v) {
        // בלי Locale כדי לא להסתבך, פשוט חתוך 2 ספרות אם צריך
        String s = String.valueOf(v);
        int dot = s.indexOf('.');
        if (dot == -1) return s;
        int end = Math.min(s.length(), dot + 3);
        return s.substring(0, end);
    }
}
