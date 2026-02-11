package com.nadav.easybudget.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nadav.easybudget.R;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.VH> {

    public interface Listener {
        void onClick(TransactionItem item);
        void onLongClick(TransactionItem item);
    }

    // ✅ מודל פנימי של האדאפטר (כמו שהיה)
    public static class TransactionItem {
        public String id;
        public String type; // "expense" / "income"
        public String title;
        public String category;
        public double amount;
        public long dateMillis;
    }

    private final List<TransactionItem> list = new ArrayList<>();
    private Listener listener;

    private final SimpleDateFormat sdf =
            new SimpleDateFormat("dd/MM/yyyy", new Locale("he", "IL"));

    // ✅ כדי שהשורה transactionAdapter = new TransactionAdapter(); תעבוד
    public TransactionAdapter() {
        this.listener = null;
    }

    public TransactionAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    // ✅ הדרך הישנה: רשימה מסוג האדאפטר
    public void setItems(List<TransactionItem> items) {
        list.clear();
        if (items != null) list.addAll(items);
        notifyDataSetChanged();
    }

    // ✅ הדרך החדשה: לקבל List של model.TransactionItem ולהמיר אוטומטית
    public void setItemsFromModel(List<com.nadav.easybudget.model.TransactionItem> modelItems) {
        list.clear();
        if (modelItems != null) {
            for (com.nadav.easybudget.model.TransactionItem m : modelItems) {
                if (m == null) continue;
                TransactionItem a = new TransactionItem();
                a.id = m.id;
                a.type = m.type;           // אצלך זה TransactionItem.TYPE_EXPENSE / TYPE_INCOME
                a.title = m.title;
                a.category = m.category;
                a.amount = m.amount;
                a.dateMillis = m.date;     // אצלך השדה נקרא date (long)
                list.add(a);
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_transaction, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        TransactionItem item = list.get(position);

        boolean isIncome = "income".equals(item.type);

        String title = item.title == null ? "" : item.title;
        String category = (item.category == null || item.category.trim().isEmpty()) ? "אחר" : item.category.trim();
        String date = item.dateMillis > 0 ? sdf.format(item.dateMillis) : "";

        h.tvTitle.setText(title);

        String typeText = isIncome ? "הכנסה" : "הוצאה";
        String sub = typeText + " • " + category + (date.isEmpty() ? "" : " • " + date);
        h.tvSub.setText(sub);

        String amountText = (isIncome ? "+₪" : "-₪") + (int) Math.round(item.amount);
        h.tvAmount.setText(amountText);
        h.tvAmount.setTextColor(isIncome ? 0xFF059669 : 0xFFDC2626);

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onClick(item);
        });

        h.itemView.setOnLongClickListener(v -> {
            if (listener != null) listener.onLongClick(item);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return list.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvTitle, tvSub, tvAmount;

        VH(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvSub = itemView.findViewById(R.id.tvSub);
            tvAmount = itemView.findViewById(R.id.tvAmount);
        }
    }
}
