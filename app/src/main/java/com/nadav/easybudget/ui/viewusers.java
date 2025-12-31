package com.nadav.easybudget.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.UserAdapter;
import com.nadav.easybudget.model.User;
import com.nadav.easybudget.services.DatabaseService;

import java.util.ArrayList;
import java.util.List;

public class viewusers extends AppCompatActivity {

    private RecyclerView rvUsers;
    private ProgressBar progressBar;
    private TextView tvEmpty;

    private UserAdapter adapter;
    private final List<User> usersList = new ArrayList<>();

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
        adapter = new UserAdapter(usersList);
        rvUsers.setAdapter(adapter);

        loadUsers();
    }

    private void loadUsers() {
        progressBar.setVisibility(View.VISIBLE);
        tvEmpty.setVisibility(View.GONE);
        rvUsers.setVisibility(View.GONE);

        DatabaseService.getInstance().getUserList(new DatabaseService.DatabaseCallback<List<User>>() {
            @Override
            public void onCompleted(List<User> list) {
                progressBar.setVisibility(View.GONE);

                usersList.clear();
                if (list != null) {
                    usersList.addAll(list);
                }

                if (usersList.isEmpty()) {
                    tvEmpty.setVisibility(View.VISIBLE);
                    rvUsers.setVisibility(View.GONE);
                } else {
                    tvEmpty.setVisibility(View.GONE);
                    rvUsers.setVisibility(View.VISIBLE);
                    adapter.notifyDataSetChanged();
                }
            }

            @Override
            public void onFailed(Exception e) {
                progressBar.setVisibility(View.GONE);
                tvEmpty.setText("שגיאה בטעינת המשתמשים: " + e.getMessage());
                tvEmpty.setVisibility(View.VISIBLE);
                rvUsers.setVisibility(View.GONE);
            }
        });
    }
}
