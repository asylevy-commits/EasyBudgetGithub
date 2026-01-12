package com.nadav.easybudget.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Alert;

import java.util.ArrayList;
import java.util.List;

public class AlertsAdapter extends RecyclerView.Adapter<AlertsAdapter.VH> {

    private final List<Alert> data = new ArrayList<>();

    public void submit(List<Alert> list) {
        data.clear();
        if (list != null) data.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.row_alert, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Alert a = data.get(position);
        h.tvType.setText(a.getType());
        h.tvMsg.setText(a.getMessage());
        h.tvStatus.setText(a.isResolved() ? "טופל ✅" : "פעיל 🔥");
    }

    @Override
    public int getItemCount() { return data.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvType, tvMsg, tvStatus;
        VH(@NonNull View itemView) {
            super(itemView);
            tvType = itemView.findViewById(R.id.tvType);
            tvMsg = itemView.findViewById(R.id.tvMsg);
            tvStatus = itemView.findViewById(R.id.tvStatus);
        }
    }
}
