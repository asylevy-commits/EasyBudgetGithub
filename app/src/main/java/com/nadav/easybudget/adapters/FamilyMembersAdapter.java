package com.nadav.easybudget.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Family;
import com.nadav.easybudget.model.FamilyMember;

import java.util.ArrayList;
import java.util.List;

/**
 * Displays a list of FamilyMember items.
 * Used in FamilyManagementActivity (parent view) and FamilyHomeActivity member list.
 */
public class FamilyMembersAdapter extends RecyclerView.Adapter<FamilyMembersAdapter.VH> {

    @FunctionalInterface
    public interface OnMemberActionListener {
        /** Called when user taps the member card to view details */
        void onViewDetails(FamilyMember member);
        /** Called when parent taps "שנה תפקיד" (change role) — no-op by default */
        default void onChangeRole(FamilyMember member) {}
        /** Called when parent taps "הסר" (remove) — no-op by default */
        default void onRemoveMember(FamilyMember member) {}
    }

    private final List<FamilyMember> items = new ArrayList<>();
    private final boolean showManageActions; // true = management screen, false = simple list
    private final OnMemberActionListener listener;
    private String currentUserUid = "";    // used to disable remove on self

    public FamilyMembersAdapter(boolean showManageActions, OnMemberActionListener listener) {
        this.showManageActions = showManageActions;
        this.listener = listener;
    }

    public void setCurrentUserUid(String uid) {
        this.currentUserUid = uid != null ? uid : "";
    }

    public void setItems(List<FamilyMember> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_family_member, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        FamilyMember m = items.get(position);

        h.tvName.setText(m.getDisplayName() != null ? m.getDisplayName() : "");

        boolean isParent = Family.ROLE_PARENT.equals(m.getRole());
        h.tvRole.setText(isParent ? "הורה" : "ילד");
        h.tvRoleBadge.setText(isParent ? "הורה" : "ילד");
        h.tvRoleBadge.setBackgroundResource(isParent
                ? R.drawable.bg_badge_parent
                : R.drawable.bg_badge_child);

        // Avatar initials
        String name = m.getDisplayName();
        if (name != null && !name.isEmpty()) {
            h.tvAvatar.setText(String.valueOf(name.charAt(0)).toUpperCase());
        } else {
            h.tvAvatar.setText("?");
        }

        // Management actions (parent-only management screen)
        if (showManageActions) {
            h.btnChangeRole.setVisibility(View.VISIBLE);
            h.btnRemove.setVisibility(View.VISIBLE);

            // Cannot remove yourself
            boolean isSelf = currentUserUid.equals(m.getUid());
            h.btnRemove.setEnabled(!isSelf);
            h.btnRemove.setAlpha(isSelf ? 0.4f : 1f);

            h.btnChangeRole.setText(isParent ? "הפוך לילד" : "הפוך להורה");

            h.btnChangeRole.setOnClickListener(v -> {
                if (listener != null) listener.onChangeRole(m);
            });
            h.btnRemove.setOnClickListener(v -> {
                if (listener != null && !isSelf) listener.onRemoveMember(m);
            });
        } else {
            h.btnChangeRole.setVisibility(View.GONE);
            h.btnRemove.setVisibility(View.GONE);
        }

        h.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onViewDetails(m);
        });
    }

    @Override
    public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView     tvAvatar, tvName, tvRole, tvRoleBadge;
        MaterialButton btnChangeRole, btnRemove;

        VH(@NonNull View itemView) {
            super(itemView);
            tvAvatar     = itemView.findViewById(R.id.tvMemberAvatar);
            tvName       = itemView.findViewById(R.id.tvMemberName);
            tvRole       = itemView.findViewById(R.id.tvMemberRole);
            tvRoleBadge  = itemView.findViewById(R.id.tvMemberRoleBadge);
            btnChangeRole = itemView.findViewById(R.id.btnChangeRole);
            btnRemove     = itemView.findViewById(R.id.btnRemoveMember);
        }
    }
}
