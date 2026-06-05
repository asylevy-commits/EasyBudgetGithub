package com.nadav.easybudget.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Category;

import java.util.ArrayList;
import java.util.List;

public class CategoriesAdapter extends RecyclerView.Adapter<CategoriesAdapter.VH> {

    public interface Listener {
        void onEdit(Category c);
        void onDelete(Category c);
    }

    private final List<Category> list = new ArrayList<>();
    private final Listener listener;

    public CategoriesAdapter(List<Category> initial, Listener listener) {
        if (initial != null) list.addAll(initial);
        this.listener = listener;
    }

    public void setItems(List<Category> items) {
        list.clear();
        if (items != null) list.addAll(items);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_category_simple, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Category c = list.get(position);
        h.tvName.setText(c.getName() == null ? "" : c.getName());

        // Show monthly budget only for expense categories that have one set
        if ("expense".equals(c.getType()) && c.getBudget() > 0) {
            h.tvBudget.setText("תקציב חודשי: ₪" + fmtAmount(c.getBudget()));
            h.tvBudget.setVisibility(View.VISIBLE);
        } else {
            h.tvBudget.setVisibility(View.GONE);
        }

        h.btnEdit.setOnClickListener(v -> {
            if (listener != null) listener.onEdit(c);
        });
        h.btnDelete.setOnClickListener(v -> {
            if (listener != null) listener.onDelete(c);
        });
    }

    @Override
    public int getItemCount() { return list.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView  tvName, tvBudget;
        ImageView btnEdit, btnDelete;

        VH(@NonNull View itemView) {
            super(itemView);
            tvName   = itemView.findViewById(R.id.tvCategoryName);
            tvBudget = itemView.findViewById(R.id.tvCategoryBudget);
            btnEdit  = itemView.findViewById(R.id.btnEdit);
            btnDelete= itemView.findViewById(R.id.btnDelete);
        }
    }

    /** Shows integer if no fractional part, otherwise 2 decimal places. */
    private String fmtAmount(double v) {
        return (v == (long) v) ? String.valueOf((long) v)
                               : String.format("%.2f", v);
    }
}
