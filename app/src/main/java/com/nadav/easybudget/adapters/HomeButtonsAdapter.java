package com.nadav.easybudget.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nadav.easybudget.R;

import java.util.ArrayList;
import java.util.List;

public class HomeButtonsAdapter extends RecyclerView.Adapter<HomeButtonsAdapter.VH> {

    public static class HomeButton {
        public final String key;
        public final String title;
        public final @DrawableRes int iconRes;
        public final @ColorInt int iconColor;

        public HomeButton(String key, String title, int iconRes, int iconColor) {
            this.key = key;
            this.title = title;
            this.iconRes = iconRes;
            this.iconColor = iconColor;
        }
    }

    public interface OnItemClick {
        void onClick(HomeButton item);
    }

    private final OnItemClick listener;
    private final List<HomeButton> items = new ArrayList<>();

    public HomeButtonsAdapter(OnItemClick listener) {
        this.listener = listener;
    }

    public void setItems(List<HomeButton> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_home_button, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        HomeButton item = items.get(position);

        h.title.setText(item.title);
        h.icon.setImageResource(item.iconRes);
        h.icon.setColorFilter(item.iconColor);

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onClick(item);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        ImageView icon;
        TextView title;

        VH(@NonNull View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.imgIcon);
            title = itemView.findViewById(R.id.tvTitle);
        }
    }
}
