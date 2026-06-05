package com.nadav.easybudget.ui;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.nadav.easybudget.R;
import com.nadav.easybudget.adapters.FamilyMembersAdapter;
import com.nadav.easybudget.model.Family;
import com.nadav.easybudget.model.FamilyMember;
import com.nadav.easybudget.services.DatabaseService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Parent-only management screen.
 * Allows a parent to:
 *   - View all family members and their roles
 *   - Change a member's role (parent <-> child)
 *   - Remove a member from the family
 */
public class FamilyManagementActivity extends AppCompatActivity {

    private RecyclerView rvManageMembers;
    private TextView tvManageFamilyName;
    private TextView tvManageFamilyCode;
    private TextView tvNoMembers;
    private MaterialButton btnBack;
    private CircularProgressIndicator progressBar;

    private FamilyMembersAdapter adapter;
    private DatabaseService db;
    private String currentUid;
    private String familyId;
    private List<FamilyMember> currentMembers = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_family_management);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = DatabaseService.getInstance();

        SharedPreferences prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);
        currentUid = prefs.getString("uid", "");

        familyId = getIntent().getStringExtra("familyId");

        tvManageFamilyName = findViewById(R.id.tvManageFamilyName);
        tvManageFamilyCode = findViewById(R.id.tvManageFamilyCode);
        tvNoMembers        = findViewById(R.id.tvManageNoMembers);
        rvManageMembers    = findViewById(R.id.rvManageMembers);
        btnBack            = findViewById(R.id.btnManageBack);
        progressBar        = findViewById(R.id.progressBarManage);

        btnBack.setOnClickListener(v -> finish());

        adapter = new FamilyMembersAdapter(true, new FamilyMembersAdapter.OnMemberActionListener() {
            @Override
            public void onViewDetails(FamilyMember member) {
                // Management screen doesn't drill into details — parent can do that from home
            }

            @Override
            public void onChangeRole(FamilyMember member) {
                String newRole = Family.ROLE_PARENT.equals(member.getRole())
                        ? Family.ROLE_CHILD
                        : Family.ROLE_PARENT;
                confirmChangeRole(member, newRole);
            }

            @Override
            public void onRemoveMember(FamilyMember member) {
                confirmRemoveMember(member);
            }
        });
        adapter.setCurrentUserUid(currentUid);
        rvManageMembers.setLayoutManager(new LinearLayoutManager(this));
        rvManageMembers.setAdapter(adapter);

        loadFamily();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadFamily();
    }

    private void loadFamily() {
        if (familyId == null || familyId.isEmpty()) {
            finish();
            return;
        }

        showLoading(true);
        db.getFamilyById(familyId, new DatabaseService.DatabaseCallback<Family>() {
            @Override
            public void onCompleted(Family family) {
                showLoading(false);
                if (family == null) {
                    finish();
                    return;
                }
                tvManageFamilyName.setText(family.getFamilyName());
                tvManageFamilyCode.setText("קוד הצטרפות: " + family.getFamilyCode());

                Map<String, FamilyMember> membersMap = family.getMembers();
                List<FamilyMember> list = membersMap != null
                        ? new ArrayList<>(membersMap.values())
                        : new ArrayList<>();

                // Verify the current user is actually a parent of this family.
                // This stops a child (or unrelated user) who somehow has the familyId
                // from reaching the management screen.
                FamilyMember myMember = membersMap != null ? membersMap.get(currentUid) : null;
                if (myMember == null || !Family.ROLE_PARENT.equals(myMember.getRole())) {
                    showLoading(false);
                    android.widget.Toast.makeText(FamilyManagementActivity.this,
                            "גישה מוגבלת להורים בלבד", android.widget.Toast.LENGTH_SHORT).show();
                    finish();
                    return;
                }

                currentMembers = list;
                if (list.isEmpty()) {
                    tvNoMembers.setVisibility(View.VISIBLE);
                    rvManageMembers.setVisibility(View.GONE);
                } else {
                    tvNoMembers.setVisibility(View.GONE);
                    rvManageMembers.setVisibility(View.VISIBLE);
                    adapter.setItems(list);
                }
            }

            @Override
            public void onFailed(Exception e) {
                showLoading(false);
                android.widget.Toast.makeText(FamilyManagementActivity.this,
                        "שגיאה בטעינת המשפחה", android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }

    private int countParents() {
        int count = 0;
        for (FamilyMember m : currentMembers) {
            if (Family.ROLE_PARENT.equals(m.getRole())) count++;
        }
        return count;
    }

    private void confirmChangeRole(FamilyMember member, String newRole) {
        // Prevent demoting the last parent
        if (Family.ROLE_CHILD.equals(newRole) && Family.ROLE_PARENT.equals(member.getRole()) && countParents() <= 1) {
            android.widget.Toast.makeText(this,
                    "לא ניתן להוריד את ההורה האחרון — יש למנות הורה נוסף קודם",
                    android.widget.Toast.LENGTH_LONG).show();
            return;
        }

        String roleHe = Family.ROLE_PARENT.equals(newRole) ? "הורה" : "ילד";
        new android.app.AlertDialog.Builder(this)
                .setTitle("שינוי תפקיד")
                .setMessage("לשנות את התפקיד של " + member.getDisplayName() + " ל" + roleHe + "?")
                .setPositiveButton("שנה", (d, w) -> doChangeRole(member, newRole))
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void doChangeRole(FamilyMember member, String newRole) {
        showLoading(true);
        db.updateFamilyMemberRole(familyId, member.getUid(), newRole,
                new DatabaseService.DatabaseCallback<Void>() {
                    @Override
                    public void onCompleted(Void o) {
                        showLoading(false);
                        android.widget.Toast.makeText(FamilyManagementActivity.this,
                                "התפקיד עודכן", android.widget.Toast.LENGTH_SHORT).show();
                        loadFamily();
                    }

                    @Override
                    public void onFailed(Exception e) {
                        showLoading(false);
                        android.widget.Toast.makeText(FamilyManagementActivity.this,
                                "שגיאה בשינוי תפקיד", android.widget.Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void confirmRemoveMember(FamilyMember member) {
        // Prevent removing the last parent
        if (Family.ROLE_PARENT.equals(member.getRole()) && countParents() <= 1) {
            android.widget.Toast.makeText(this,
                    "לא ניתן להסיר את ההורה האחרון — יש למנות הורה נוסף קודם",
                    android.widget.Toast.LENGTH_LONG).show();
            return;
        }

        new android.app.AlertDialog.Builder(this)
                .setTitle("הסרת חבר")
                .setMessage("להסיר את " + member.getDisplayName() + " מהמשפחה?")
                .setPositiveButton("הסר", (d, w) -> doRemoveMember(member))
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void doRemoveMember(FamilyMember member) {
        showLoading(true);
        db.removeFamilyMember(familyId, member.getUid(),
                new DatabaseService.DatabaseCallback<Void>() {
                    @Override
                    public void onCompleted(Void o) {
                        showLoading(false);
                        android.widget.Toast.makeText(FamilyManagementActivity.this,
                                member.getDisplayName() + " הוסר מהמשפחה",
                                android.widget.Toast.LENGTH_SHORT).show();
                        loadFamily();
                    }

                    @Override
                    public void onFailed(Exception e) {
                        showLoading(false);
                        android.widget.Toast.makeText(FamilyManagementActivity.this,
                                "שגיאה בהסרת החבר", android.widget.Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
    }
}
