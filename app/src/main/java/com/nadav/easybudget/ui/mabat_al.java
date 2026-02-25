package com.nadav.easybudget.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.firebase.auth.FirebaseAuth;
import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.model.Goal;
import com.nadav.easybudget.model.User;
import com.nadav.easybudget.services.DatabaseService;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;

public class mabat_al extends AppCompatActivity {

    // Period types
    private static final int PERIOD_WEEK = 0;
    private static final int PERIOD_MONTH = 1;
    private static final int PERIOD_ALL = 2;

    private int currentPeriod = PERIOD_MONTH;

    // Header + total
    private TextView tvBalance;
    private TextView tvBalanceSubtitle;

    // Greeting
    private TextView tvGreeting;
    private TextView tvAvatar;
    private TextView tvDate;

    // Goal cards mapping (include root id -> card)
    private final HashMap<Integer, GoalCard> goalCards = new HashMap<>();

    // budget goals by categoryName (Goal.type == "budget")
    private final HashMap<String, Goal> budgetGoalsByCategory = new HashMap<>();

    // Categories used in UI (MUST match Expense.category strings in your DB)
    private static final String CAT_GAMES = "משחקים";
    private static final String CAT_SUPER = "סופר";
    private static final String CAT_PAYMENTS = "תשלומים";
    private static final String CAT_STUDY = "לימודים";
    private static final String CAT_TRANSPORT = "תחבורה";
    private static final String CAT_FOOD = "אוכל";
    private static final String CAT_ORDERS = "הזמנות";
    private static final String CAT_CLOTHES = "בגדים";
    private static final String CAT_FIXED = "קבוע";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_mabat_al);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        tvBalance = findViewById(R.id.tvBalance);
        tvBalanceSubtitle = findViewById(R.id.tvBalanceSubtitle);

        tvGreeting = findViewById(R.id.tvGreeting);
        tvAvatar = findViewById(R.id.tvAvatar);
        tvDate = findViewById(R.id.tvDate);

        setupHeaderDate();
        loadUserHeader();

        setupSegments();
        setupBottomNav();
        bindGoalCards();

        // Load goals first, then expenses
        loadBudgetGoalsThenRefresh();
    }

    // ---------------------------
    // Header (date + user)
    // ---------------------------

    private void setupHeaderDate() {
        try {
            Locale he = new Locale("he", "IL");
            SimpleDateFormat sdf = new SimpleDateFormat("EEEE, d בMMMM", he);
            tvDate.setText(sdf.format(System.currentTimeMillis()));
        } catch (Exception e) {
            tvDate.setText("");
        }
    }

    private void loadUserHeader() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            tvGreeting.setText("היי 👋");
            tvAvatar.setText("");
            return;
        }

        DatabaseService.getInstance().getUser(uid, new DatabaseService.DatabaseCallback<User>() {
            @Override
            public void onCompleted(User user) {
                String name = "";
                try {
                    name = (user != null && user.getFullName() != null) ? user.getFullName().trim() : "";
                } catch (Exception ignored) {}

                if (name.isEmpty()) name = "משתמש";

                tvGreeting.setText("היי 👋, " + name);
                tvAvatar.setText(name.substring(0, 1));
            }

            @Override
            public void onFailed(Exception e) {
                tvGreeting.setText("היי 👋");
                tvAvatar.setText("");
            }
        });
    }

    // ---------------------------
    // Segments (week/month/all)
    // ---------------------------

    private void setupSegments() {
        MaterialButtonToggleGroup toggle = findViewById(R.id.togglePeriod);

        toggle.check(R.id.btnMonth);
        currentPeriod = PERIOD_MONTH;
        updateSubtitleForPeriod();

        toggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;

            if (checkedId == R.id.btnWeek) currentPeriod = PERIOD_WEEK;
            else if (checkedId == R.id.btnMonth) currentPeriod = PERIOD_MONTH;
            else currentPeriod = PERIOD_ALL;

            updateSubtitleForPeriod();
            refreshAllFromDb();
        });

        MaterialButton btnAi = findViewById(R.id.btnAiChat);
        btnAi.setOnClickListener(v -> {
            // intentionally empty for now
        });
    }

    private void updateSubtitleForPeriod() {
        if (currentPeriod == PERIOD_WEEK) tvBalanceSubtitle.setText("השבוע");
        else if (currentPeriod == PERIOD_MONTH) tvBalanceSubtitle.setText("מתחילת החודש");
        else tvBalanceSubtitle.setText("כל הזמן");
    }

    // ---------------------------
    // Bottom nav (your ids)
    // ---------------------------

    private void setupBottomNav() {
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);

        try { bottomNav.setSelectedItemId(R.id.nav_home); } catch (Exception ignored) {}

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();

            if (id == R.id.nav_home) return true;

            if (id == R.id.nav_manage) {
                startActivity(new Intent(mabat_al.this, niol.class));
                return true;
            }

            if (id == R.id.nav_categories) {
                startActivity(new Intent(mabat_al.this, categories.class));
                return true;
            }

            if (id == R.id.nav_profile) {
                startActivity(new Intent(mabat_al.this, settings.class));
                return true;
            }

            return false;
        });
    }

    // ---------------------------
    // Goals cards binding
    // ---------------------------

    private void bindGoalCards() {
        goalCards.clear();

        goalCards.put(R.id.goalGames,     new GoalCard(R.id.goalGames,     CAT_GAMES,     "משחקים",  android.R.drawable.ic_media_play));
        goalCards.put(R.id.goalSuper,     new GoalCard(R.id.goalSuper,     CAT_SUPER,     "סופר",    android.R.drawable.ic_menu_agenda));
        goalCards.put(R.id.goalPayments,  new GoalCard(R.id.goalPayments,  CAT_PAYMENTS,  "תשלומים", android.R.drawable.ic_menu_send));
        goalCards.put(R.id.goalStudy,     new GoalCard(R.id.goalStudy,     CAT_STUDY,     "לימודים", android.R.drawable.ic_menu_edit));
        goalCards.put(R.id.goalTransport, new GoalCard(R.id.goalTransport, CAT_TRANSPORT, "תחבורה",  android.R.drawable.ic_menu_compass));
        goalCards.put(R.id.goalFood,      new GoalCard(R.id.goalFood,      CAT_FOOD,      "אוכל",    android.R.drawable.ic_menu_crop));
        goalCards.put(R.id.goalOrders,    new GoalCard(R.id.goalOrders,    CAT_ORDERS,    "הזמנות",  android.R.drawable.ic_menu_add));
        goalCards.put(R.id.goalClothes,   new GoalCard(R.id.goalClothes,   CAT_CLOTHES,   "בגדים",   android.R.drawable.ic_menu_gallery));
        goalCards.put(R.id.goalFixed,     new GoalCard(R.id.goalFixed,     CAT_FIXED,     "קבוע",    android.R.drawable.ic_lock_lock));

        for (GoalCard card : goalCards.values()) {
            card.bindViews();
            card.setTitle(card.displayTitle);
            card.setValueText("0");
            card.setRing(1, 0); // max=1 כדי לא להיתקע על 0/0
        }
    }

    // ---------------------------
    // Load goals then refresh
    // ---------------------------

    private void loadBudgetGoalsThenRefresh() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        DatabaseService.getInstance().getGoalList(uid, new DatabaseService.DatabaseCallback<List<Goal>>() {
            @Override
            public void onCompleted(List<Goal> goals) {
                budgetGoalsByCategory.clear();

                if (goals != null) {
                    for (Goal g : goals) {
                        if (g == null) continue;

                        String type = safeStr(g.getType()).toLowerCase(Locale.ROOT);
                        if (!type.equals(Goal.TYPE_BUDGET)) continue;

                        String cat = safeStr(g.getCategoryName());
                        if (cat.isEmpty()) continue;

                        budgetGoalsByCategory.put(cat, g);
                    }
                }

                refreshAllFromDb();
            }

            @Override
            public void onFailed(Exception e) {
                budgetGoalsByCategory.clear();
                refreshAllFromDb();
            }
        });
    }

    // ---------------------------
    // Refresh page using DB data
    // ---------------------------

    private void refreshAllFromDb() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        long fromMs = getPeriodFromMillis(currentPeriod);
        long toMs = System.currentTimeMillis();

        DatabaseService.getInstance().getExpenseListBetweenNoIndex(uid, fromMs, toMs,
                new DatabaseService.DatabaseCallback<List<Expense>>() {
                    @Override
                    public void onCompleted(List<Expense> expenses) {
                        if (expenses == null) expenses = new ArrayList<>();

                        double total = 0.0;
                        HashMap<String, Double> sumByCat = new HashMap<>();

                        for (Expense ex : expenses) {
                            if (ex == null) continue;

                            // אם בטעות נשמר date=0 בעבר
                            long d = ex.getDate();
                            if (d <= 0) d = System.currentTimeMillis();

                            // ביטחון כפול
                            if (d < fromMs || d > toMs) continue;

                            double amount = ex.getAmount();
                            total += amount;

                            String catKey = normalizeCategory(safeStr(ex.getCategory()));

                            Double prev = sumByCat.get(catKey);
                            sumByCat.put(catKey, (prev == null ? 0.0 : prev) + amount);
                        }

                        tvBalance.setText(formatNoDecimals(total));

                        // ✅ "כמו עוגה" לפי סך הוצאות התקופה:
                        int ringMax = (int) Math.round(total);
                        if (ringMax <= 0) ringMax = 1;

                        // אם אתה רוצה במקום זה "מקסימום 1000", תחליף ל:
                        // int ringMax = 1000;

                        for (GoalCard card : goalCards.values()) {
                            String cardKey = normalizeCategory(card.categoryKey);
                            double spent = sumByCat.containsKey(cardKey) ? sumByCat.get(cardKey) : 0.0;

                            int spentInt = (int) Math.round(spent);
                            if (spentInt < 0) spentInt = 0;

                            Goal goal = budgetGoalsByCategory.get(card.categoryKey);
                            if (goal != null) {
                                double target = goal.getTargetAmount();
                                card.setValueText(formatNoDecimals(spent) + "/" + formatNoDecimals(target));
                            } else {
                                card.setValueText(formatNoDecimals(spent));
                            }

                            // ✅ מילוי טבעת לפי spent מתוך total
                            card.setRing(ringMax, spentInt);
                        }
                    }

                    @Override
                    public void onFailed(Exception e) {
                        tvBalance.setText("0");
                        for (GoalCard card : goalCards.values()) {
                            card.setValueText("0");
                            card.setRing(1, 0);
                        }
                    }
                });
    }

    // ---------------------------
    // Period boundaries
    // ---------------------------

    private long getPeriodFromMillis(int period) {
        Calendar cal = Calendar.getInstance();

        if (period == PERIOD_WEEK) {
            // שבוע ישראלי: ראשון
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);

            int dow = cal.get(Calendar.DAY_OF_WEEK); // 1=Sunday ... 7=Saturday
            int daysFromSunday = (dow - Calendar.SUNDAY + 7) % 7;
            cal.add(Calendar.DAY_OF_MONTH, -daysFromSunday);

            return cal.getTimeInMillis();
        }

        if (period == PERIOD_MONTH) {
            cal.set(Calendar.DAY_OF_MONTH, 1);
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            return cal.getTimeInMillis();
        }

        return 0L; // all time
    }

    // ---------------------------
    // Helpers
    // ---------------------------

    private String safeStr(String s) {
        return (s == null) ? "" : s.trim();
    }

    private String formatNoDecimals(double value) {
        long rounded = Math.round(value);
        return String.valueOf(rounded);
    }

    // מנרמל קטגוריה: מסיר סוגריים/אמוג'ים/ריבוי רווחים ומחזיר מפתח אחיד
    private String normalizeCategory(String s) {
        s = safeStr(s);
        if (s.isEmpty()) return "אחר";

        s = s.replaceAll("\\(.*?\\)", "").trim();
        s = s.replaceAll("[^\\p{L}\\p{N}\\s]", "").trim();
        s = s.replaceAll("\\s+", " ").trim();

        if (s.contains("משחק")) return "משחקים";
        if (s.contains("סופר") || s.contains("קניות")) return "סופר";
        if (s.contains("תשלום")) return "תשלומים";
        if (s.contains("לימוד") || s.contains("בית ספר") || s.contains("ביהס")) return "לימודים";
        if (s.contains("תחבור") || s.contains("דלק") || s.contains("אוטובוס") || s.contains("מונית")) return "תחבורה";
        if (s.contains("אוכל") || s.contains("מסעד") || s.contains("מזון")) return "אוכל";
        if (s.contains("הזמנ") || s.contains("וולט") || s.contains("משלוח")) return "הזמנות";
        if (s.contains("בגד") || s.contains("נעל")) return "בגדים";
        if (s.contains("קבוע") || s.contains("שכירות") || s.contains("חשבונות")) return "קבוע";

        return s;
    }

    // ---------------------------
    // GoalCard helper
    // ---------------------------

    private class GoalCard {
        final int rootId;
        final String categoryKey;
        final String displayTitle;
        final int iconRes;

        TextView tvTitle;
        TextView tvValue;
        CircularProgressIndicator progress;

        GoalCard(int rootId, String categoryKey, String displayTitle, int iconRes) {
            this.rootId = rootId;
            this.categoryKey = categoryKey;
            this.displayTitle = displayTitle;
            this.iconRes = iconRes;
        }

        void bindViews() {
            android.view.View root = findViewById(rootId);
            if (root == null) return;

            tvTitle = root.findViewById(R.id.goalTitle);
            tvValue = root.findViewById(R.id.goalValue);
            progress = root.findViewById(R.id.goalProgress);

            try {
                android.widget.ImageView iv = root.findViewById(R.id.goalIcon);
                if (iv != null) iv.setImageResource(iconRes);
            } catch (Exception ignored) {}
        }

        void setTitle(@NonNull String title) {
            if (tvTitle != null) tvTitle.setText(title);
        }

        void setValueText(@NonNull String text) {
            if (tvValue != null) tvValue.setText(text);
        }

        // ✅ טבעת לפי ערכים (לא אחוזים)
        void setRing(int max, int value) {
            if (progress == null) return;

            if (max <= 0) max = 1;
            if (value < 0) value = 0;
            if (value > max) value = max;

            progress.setMax(max);
            progress.setProgressCompat(value, true);
        }
    }
}