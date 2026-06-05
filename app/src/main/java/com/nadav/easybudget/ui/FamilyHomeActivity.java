package com.nadav.easybudget.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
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
import com.nadav.easybudget.model.User;
import com.nadav.easybudget.services.DatabaseService;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Main Family Mode hub.
 *
 * States:
 *  1. User has no family → shows "no family" onboarding (create / join buttons)
 *  2. User is a PARENT  → shows family name, join code, member list with spending
 *  3. User is a CHILD   → shows family membership card, own summary only
 */
public class FamilyHomeActivity extends AppCompatActivity {

    // Panels
    private LinearLayout panelNoFamily;
    private LinearLayout panelParentView;
    private LinearLayout panelChildView;
    private CircularProgressIndicator progressBar;

    // No-family panel
    private MaterialButton btnCreateFamily;
    private MaterialButton btnJoinFamily;

    // Parent panel
    private TextView tvFamilyNameParent;
    private TextView tvFamilyCode;
    private TextView tvFamilyCodeLabel;
    private TextView tvMemberCount;
    private RecyclerView rvMembers;
    private MaterialButton btnManageFamily;
    private MaterialButton btnFamilyBudget;
    private MaterialButton btnFamilySummary;
    private TextView tvNoMembersParent;

    // Child panel
    private TextView tvFamilyNameChild;
    private TextView tvChildRoleLabel;
    private TextView tvChildMemberCount;

    private MaterialButton btnBack;
    private MaterialButton btnLeaveFamilyParent;
    private MaterialButton btnLeaveFamilyChild;

    private FamilyMembersAdapter membersAdapter;
    private DatabaseService db;
    private String currentUid;
    private String currentFamilyId;
    private boolean isParent;
    private boolean isFirstResume = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_family_home);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = DatabaseService.getInstance();

        SharedPreferences prefs = getSharedPreferences("MyPrefs", MODE_PRIVATE);
        currentUid = prefs.getString("uid", "");

        bindViews();
        setupListeners();

        showLoading(true);
        loadUserAndFamily();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Skip the first onResume (already loaded in onCreate)
        if (isFirstResume) {
            isFirstResume = false;
            return;
        }
        // Reload on return from Create/Join/Management screens
        showLoading(true);
        loadUserAndFamily();
    }

    private void bindViews() {
        progressBar      = findViewById(R.id.progressBarFamily);

        panelNoFamily    = findViewById(R.id.panelNoFamily);
        panelParentView  = findViewById(R.id.panelParentView);
        panelChildView   = findViewById(R.id.panelChildView);

        btnCreateFamily  = findViewById(R.id.btnCreateFamily);
        btnJoinFamily    = findViewById(R.id.btnJoinFamily);

        tvFamilyNameParent = findViewById(R.id.tvFamilyNameParent);
        tvFamilyCode       = findViewById(R.id.tvFamilyCode);
        tvFamilyCodeLabel  = findViewById(R.id.tvFamilyCodeLabel);
        tvMemberCount      = findViewById(R.id.tvMemberCount);
        rvMembers          = findViewById(R.id.rvFamilyMembers);
        btnManageFamily    = findViewById(R.id.btnManageFamily);
        btnFamilyBudget    = findViewById(R.id.btnFamilyBudget);
        btnFamilySummary   = findViewById(R.id.btnFamilySummary);
        tvNoMembersParent  = findViewById(R.id.tvNoMembersParent);

        tvFamilyNameChild   = findViewById(R.id.tvFamilyNameChild);
        tvChildRoleLabel    = findViewById(R.id.tvChildRoleLabel);
        tvChildMemberCount  = findViewById(R.id.tvChildMemberCount);

        btnBack               = findViewById(R.id.btnFamilyBack);
        btnLeaveFamilyParent  = findViewById(R.id.btnLeaveFamilyParent);
        btnLeaveFamilyChild   = findViewById(R.id.btnLeaveFamilyChild);

        // RecyclerView — simple list, no management actions on home screen
        membersAdapter = new FamilyMembersAdapter(false, member -> {
            // Parent taps member → member detail
            if (isParent) {
                Intent intent = new Intent(this, FamilyMemberDetailActivity.class);
                intent.putExtra("memberUid",  member.getUid());
                intent.putExtra("memberName", member.getDisplayName());
                intent.putExtra("memberRole", member.getRole());
                startActivity(intent);
            }
        });
        membersAdapter.setCurrentUserUid(currentUid);
        rvMembers.setLayoutManager(new LinearLayoutManager(this));
        rvMembers.setAdapter(membersAdapter);
    }

    private void setupListeners() {
        btnBack.setOnClickListener(v -> finish());

        btnCreateFamily.setOnClickListener(v ->
                startActivity(new Intent(this, CreateFamilyActivity.class)));

        btnJoinFamily.setOnClickListener(v ->
                startActivity(new Intent(this, JoinFamilyActivity.class)));

        btnManageFamily.setOnClickListener(v -> {
            Intent i = new Intent(this, FamilyManagementActivity.class);
            i.putExtra("familyId", currentFamilyId);
            startActivity(i);
        });

        btnFamilyBudget.setOnClickListener(v -> {
            Intent i = new Intent(this, FamilyBudgetActivity.class);
            i.putExtra("familyId", currentFamilyId);
            i.putExtra("isParent", isParent);
            startActivity(i);
        });

        btnFamilySummary.setOnClickListener(v -> {
            Intent i = new Intent(this, FamilySummaryActivity.class);
            i.putExtra("familyId", currentFamilyId);
            startActivity(i);
        });

        btnLeaveFamilyParent.setOnClickListener(v -> confirmLeaveFamily());
        btnLeaveFamilyChild.setOnClickListener(v -> confirmLeaveFamily());
    }

    private void loadUserAndFamily() {
        if (currentUid.isEmpty()) {
            showLoading(false);
            showPanel(panelNoFamily);
            return;
        }

        db.getUser(currentUid, new DatabaseService.DatabaseCallback<User>() {
            @Override
            public void onCompleted(User user) {
                if (user == null || !user.isInFamily()) {
                    showLoading(false);
                    showPanel(panelNoFamily);
                    return;
                }
                currentFamilyId = user.getFamilyId();
                isParent = user.isFamilyParent();

                db.getFamilyById(currentFamilyId, new DatabaseService.DatabaseCallback<Family>() {
                    @Override
                    public void onCompleted(Family family) {
                        showLoading(false);
                        if (family == null) {
                            // Stale family reference — reset user
                            db.updateUserFamilyInfo(currentUid, null, null, null);
                            showPanel(panelNoFamily);
                            return;
                        }
                        if (isParent) {
                            bindParentView(family);
                        } else {
                            bindChildView(family);
                        }
                    }

                    @Override
                    public void onFailed(Exception e) {
                        showLoading(false);
                        showPanel(panelNoFamily);
                    }
                });
            }

            @Override
            public void onFailed(Exception e) {
                showLoading(false);
                showPanel(panelNoFamily);
            }
        });
    }

    private void bindParentView(Family family) {
        tvFamilyNameParent.setText(family.getFamilyName());
        tvFamilyCode.setText(family.getFamilyCode());

        // Tap code to copy
        tvFamilyCode.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText("Family Code", family.getFamilyCode()));
            android.widget.Toast.makeText(this, "הקוד הועתק!", android.widget.Toast.LENGTH_SHORT).show();
        });

        Map<String, FamilyMember> membersMap = family.getMembers();
        int count = membersMap != null ? membersMap.size() : 0;
        tvMemberCount.setText(count + " חברי משפחה");

        List<FamilyMember> memberList = membersMap != null
                ? new ArrayList<>(membersMap.values())
                : new ArrayList<>();

        if (memberList.isEmpty()) {
            tvNoMembersParent.setVisibility(View.VISIBLE);
            rvMembers.setVisibility(View.GONE);
        } else {
            tvNoMembersParent.setVisibility(View.GONE);
            rvMembers.setVisibility(View.VISIBLE);
            membersAdapter.setItems(memberList);
        }

        showPanel(panelParentView);
    }

    private void bindChildView(Family family) {
        tvFamilyNameChild.setText(family.getFamilyName());
        tvChildRoleLabel.setText("התפקיד שלך: ילד");

        Map<String, FamilyMember> membersMap = family.getMembers();
        int count = membersMap != null ? membersMap.size() : 0;
        tvChildMemberCount.setText("המשפחה מורכבת מ-" + count + " חברים");

        showPanel(panelChildView);
    }

    private void confirmLeaveFamily() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("עזיבת משפחה")
                .setMessage("האם אתה בטוח שברצונך לעזוב את המשפחה?")
                .setPositiveButton("עזוב", (d, w) -> doLeaveFamily())
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void doLeaveFamily() {
        if (currentFamilyId == null) return;
        showLoading(true);
        db.leaveFamily(currentFamilyId, currentUid, new DatabaseService.DatabaseCallback<Void>() {
            @Override
            public void onCompleted(Void o) {
                currentFamilyId = null;
                showLoading(false);
                showPanel(panelNoFamily);
                android.widget.Toast.makeText(FamilyHomeActivity.this,
                        "עזבת את המשפחה", android.widget.Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onFailed(Exception e) {
                showLoading(false);
                android.widget.Toast.makeText(FamilyHomeActivity.this,
                        "שגיאה בעזיבת המשפחה", android.widget.Toast.LENGTH_SHORT).show();
            }
        });
    }

    // ---- Helpers ----

    private void showLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) {
            panelNoFamily.setVisibility(View.GONE);
            panelParentView.setVisibility(View.GONE);
            panelChildView.setVisibility(View.GONE);
        }
    }

    private void showPanel(LinearLayout panel) {
        panelNoFamily.setVisibility(View.GONE);
        panelParentView.setVisibility(View.GONE);
        panelChildView.setVisibility(View.GONE);
        panel.setVisibility(View.VISIBLE);
    }
}
