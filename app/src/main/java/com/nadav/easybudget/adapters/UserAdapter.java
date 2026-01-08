package com.nadav.easybudget.adapters;

import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.nadav.easybudget.R;
import com.nadav.easybudget.model.User;
import com.nadav.easybudget.ui.changeuser;

import java.util.List;

public class UserAdapter extends RecyclerView.Adapter<UserAdapter.UserVH> {

    public static class UserRow {
        public final String uid;
        public final User user;

        public UserRow(String uid, User user) {
            this.uid = uid;
            this.user = user;
        }
    }

    private final List<UserRow> rows;

    public UserAdapter(List<UserRow> rows) {
        this.rows = rows;
    }

    @NonNull
    @Override
    public UserVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_user, parent, false);
        return new UserVH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull UserVH holder, int position) {
        UserRow row = rows.get(position);
        User u = row.user;

        // שם
        holder.tvName.setText(u.getFullName() != null ? u.getFullName() : "");

        // אימייל
        holder.tvEmail.setText(u.getEmail() != null ? u.getEmail() : "");

        // טלפון (מחליף את ה-050-0000000 הקשיח)
        String phone = u.getPhone();
        if (phone == null) phone = "";
        holder.tvPhone.setText(phone);

        // ROLE (מחליף את "מנהל" הקשיח)
        if (u.isAdmin()) {
            holder.tvRole.setVisibility(View.VISIBLE);
            holder.tvRole.setText("מנהל");
        } else {
            // הכי יפה: להסתיר למשתמש רגיל
            holder.tvRole.setVisibility(View.GONE);
            // אם אתה רוצה במקום זה "משתמש":
            // holder.tvRole.setVisibility(View.VISIBLE);
            // holder.tvRole.setText("משתמש");
        }

        holder.btnEdit.setOnClickListener(v -> {
            Intent i = new Intent(v.getContext(), changeuser.class);
            i.putExtra(changeuser.EXTRA_UID, row.uid); // ✅ UID אמיתי מה-key
            v.getContext().startActivity(i);
        });
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class UserVH extends RecyclerView.ViewHolder {

        TextView tvRole, tvName, tvEmail, tvPhone;
        MaterialButton btnEdit;

        UserVH(@NonNull View itemView) {
            super(itemView);
            tvRole = itemView.findViewById(R.id.tvUserRole);
            tvName = itemView.findViewById(R.id.tvUserName);
            tvEmail = itemView.findViewById(R.id.tvUserEmail);
            tvPhone = itemView.findViewById(R.id.tvUserPhone);
            btnEdit = itemView.findViewById(R.id.btnEditUser);
        }
    }
}
