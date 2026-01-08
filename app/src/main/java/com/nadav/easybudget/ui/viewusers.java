package com.nadav.easybudget.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.UserAdapter;
import com.nadav.easybudget.model.User;

import java.util.ArrayList;
import java.util.List;

public class viewusers extends AppCompatActivity {

    private RecyclerView rvUsers;
    private ProgressBar progressBar;
    private TextView tvEmpty;

    private UserAdapter adapter;
    private final List<UserAdapter.UserRow> rows = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_viewusers);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        rvUsers = findViewById(R.id.rvUsers);
        progressBar = findViewById(R.id.progressUsers);
        tvEmpty = findViewById(R.id.tvEmptyUsers);

        rvUsers.setLayoutManager(new LinearLayoutManager(this));
        adapter = new UserAdapter(rows);
        rvUsers.setAdapter(adapter);

        loadUsers();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadUsers();
    }

    private void loadUsers() {
        progressBar.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);
        rvUsers.setVisibility(View.GONE);

        FirebaseDatabase.getInstance().getReference("users")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        progressBar.setVisibility(View.GONE);

                        rows.clear();

                        for (DataSnapshot child : snapshot.getChildren()) {
                            String uidKey = child.getKey(); // ✅ זה ה-UID האמיתי
                            User user = child.getValue(User.class);
                            if (uidKey != null && user != null) {
                                rows.add(new UserAdapter.UserRow(uidKey, user));
                            }
                        }

                        if (rows.isEmpty()) {
                            tvEmpty.setVisibility(View.VISIBLE);
                            rvUsers.setVisibility(View.GONE);
                        } else {
                            tvEmpty.setVisibility(View.GONE);
                            rvUsers.setVisibility(View.VISIBLE);
                            adapter.notifyDataSetChanged();
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        progressBar.setVisibility(View.GONE);
                        tvEmpty.setText("שגיאה בטעינת המשתמשים: " + error.getMessage());
                        tvEmpty.setVisibility(View.VISIBLE);
                        rvUsers.setVisibility(View.GONE);
                    }
                });
    }
}
