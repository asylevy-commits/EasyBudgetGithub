package com.nadav.easybudget.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Expense;

import java.util.List;

/**
 * Adapter לרשימת הוצאות
 */
public class ExpenseAdapter extends RecyclerView.Adapter<ExpenseAdapter.ViewHolder> {

    private final List<Expense> expenseList;

    public ExpenseAdapter(List<Expense> expenseList) {
        this.expenseList = expenseList;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_selected_expense, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Expense expense = expenseList.get(position);
        if (expense == null) return;

        // במודל שלך השדה הוא title, לא name
        holder.expenseNameTextView.setText(expense.getTitle());

        // אם בעתיד יהיה לך תמונה – תוכל לטעון אותה לכאן (Glide וכו')
        // כרגע נשאיר את האייקון הדיפולטי מה-XML
    }

    @Override
    public int getItemCount() {
        return expenseList != null ? expenseList.size() : 0;
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        public final TextView expenseNameTextView;
        public final ImageView expenseImageView;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            expenseNameTextView = itemView.findViewById(R.id.expense_name_text_view);
            expenseImageView = itemView.findViewById(R.id.expense_image_view);
        }
    }
}
