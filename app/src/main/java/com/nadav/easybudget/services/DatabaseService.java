    package com.nadav.easybudget.services;

    import android.util.Log;
    import com.nadav.easybudget.model.Alert;
    import com.nadav.easybudget.model.Family;
    import com.nadav.easybudget.model.FamilyMember;


    import androidx.annotation.NonNull;
    import androidx.annotation.Nullable;

    import com.google.firebase.auth.FirebaseAuth;
    import com.nadav.easybudget.model.Category;

    import com.google.firebase.database.*;
    import com.nadav.easybudget.model.Expense;
    import com.nadav.easybudget.model.Goal;
    import com.nadav.easybudget.model.Income;
    import com.nadav.easybudget.model.User;

    import java.util.ArrayList;
    import java.util.HashMap;
    import java.util.List;
    import java.util.Map;
    import java.util.Objects;

    public class DatabaseService {

        private static final String TAG = "DatabaseService";

        private static final String USERS_PATH    = "users";
        private static final String INCOMES_PATH  = "incomes";
        private static final String EXPENSES_PATH = "expenses";
        private static final String GOALS_PATH    = "goals";

        public interface DatabaseCallback<T> {
            void onCompleted(T object);
            void onFailed(Exception e);
        }

        private static DatabaseService instance;
        private final DatabaseReference databaseReference;

        private DatabaseService() {
            databaseReference = FirebaseDatabase.getInstance().getReference();
        }

        public static DatabaseService getInstance() {
            if (instance == null) instance = new DatabaseService();
            return instance;
        }

        // -------------------------------------------------
        // Generic helpers
        // -------------------------------------------------

        private DatabaseReference readData(@NonNull String path) {
            return databaseReference.child(path);
        }

        private void writeData(String path, Object data, @Nullable DatabaseCallback<Void> callback) {
            readData(path).setValue(data).addOnCompleteListener(task -> {
                if (task.isSuccessful()) {
                    if (callback != null) callback.onCompleted(null);
                } else {
                    if (callback != null) callback.onFailed(task.getException());
                }
            });
        }

        private void deleteData(String path, @Nullable DatabaseCallback<Void> callback) {
            readData(path).removeValue().addOnCompleteListener(task -> {
                if (callback == null) return;
                if (task.isSuccessful()) callback.onCompleted(null);
                else callback.onFailed(task.getException());
            });
        }

        private <T> void getData(String path, Class<T> clazz, DatabaseCallback<T> callback) {
            readData(path).get().addOnCompleteListener(task -> {
                if (!task.isSuccessful()) {
                    callback.onFailed(task.getException());
                    return;
                }
                callback.onCompleted(task.getResult().getValue(clazz));
            });
        }


        private <T> void getDataList(String path, Class<T> clazz, DatabaseCallback<List<T>> callback) {
            readData(path).get().addOnCompleteListener(task -> {
                if (!task.isSuccessful()) {
                    callback.onFailed(task.getException());
                    return;
                }

                List<T> list = new ArrayList<>();
                for (DataSnapshot ds : task.getResult().getChildren()) {
                    T t = ds.getValue(clazz);
                    if (t != null) {
                        list.add(t);
                    }
                }

                callback.onCompleted(list);
            });
        }

        // -------------------------------------------------
        // USER SECTION
        // -------------------------------------------------

        /**
         * CREATE USER (with FirebaseAuth)
         */
        public void createNewUser(@NonNull User user, @Nullable DatabaseCallback<String> callback) {
            FirebaseAuth mAuth = FirebaseAuth.getInstance();

            mAuth.createUserWithEmailAndPassword(user.getEmail(), user.getPassword())
                    .addOnCompleteListener(task -> {

                        if (!task.isSuccessful()) {
                            if (callback != null)
                                callback.onFailed(task.getException());
                            return;
                        }

                        String uid = Objects.requireNonNull(mAuth.getCurrentUser()).getUid();
                        user.setUid(uid);

                        writeData(USERS_PATH + "/" + uid, user, new DatabaseCallback<Void>() {
                            @Override
                            public void onCompleted(Void object) {
                                if (callback != null) callback.onCompleted(uid);
                            }

                            @Override
                            public void onFailed(Exception e) {
                                if (callback != null) callback.onFailed(e);
                            }
                        });
                    });
        }

        /**
         * LOGIN (if תרצה להשתמש במקום מה שיש ב-login activity)
         */
        public void loginUser(@NonNull String email, @NonNull String password,
                              @Nullable DatabaseCallback<String> callback) {

            FirebaseAuth mAuth = FirebaseAuth.getInstance();

            mAuth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(task -> {

                        if (!task.isSuccessful()) {
                            if (callback != null)
                                callback.onFailed(task.getException());
                            return;
                        }

                        String uid = Objects.requireNonNull(mAuth.getCurrentUser()).getUid();
                        if (callback != null) callback.onCompleted(uid);
                    });
        }

        /**
         * GET USER BY UID
         */
        public void getUser(@NonNull String uid, @NonNull DatabaseCallback<User> callback) {
            getData(USERS_PATH + "/" + uid, User.class, callback);
        }

        /**
         * GET ALL USERS
         */
        public void getUserList(@NonNull DatabaseCallback<List<User>> callback) {
            getDataList(USERS_PATH, User.class, callback);
        }

        /**
         * DELETE USER
         */
        public void deleteUser(@NonNull String uid, @Nullable DatabaseCallback<Void> callback) {
            deleteData(USERS_PATH + "/" + uid, callback);
        }

        /**
         * CHECK IF EMAIL EXISTS
         */
        public void checkIfEmailExists(@NonNull String email,
                                       @NonNull DatabaseCallback<Boolean> callback) {

            readData(USERS_PATH).get().addOnCompleteListener(task -> {

                if (!task.isSuccessful()) {
                    callback.onFailed(task.getException());
                    return;
                }

                boolean exists = false;

                for (DataSnapshot ds : task.getResult().getChildren()) {
                    String dbEmail = ds.child("email").getValue(String.class);

                    if (dbEmail != null && dbEmail.equalsIgnoreCase(email)) {
                        exists = true;
                        break;
                    }
                }

                callback.onCompleted(exists);
            });
        }

        /**
         * Get user by email + password (scan, בלי Auth)
         */
        public void getUserByEmailAndPassword(@NonNull String email,
                                              @NonNull String password,
                                              @NonNull DatabaseCallback<User> callback) {

            readData(USERS_PATH).get().addOnCompleteListener(task -> {

                if (!task.isSuccessful()) {
                    callback.onFailed(task.getException());
                    return;
                }

                for (DataSnapshot ds : task.getResult().getChildren()) {

                    User user = ds.getValue(User.class);

                    if (user != null &&
                            user.getEmail().equalsIgnoreCase(email) &&
                            user.getPassword().equals(password)) {

                        callback.onCompleted(user);
                        return;
                    }
                }

                callback.onFailed(new Exception("Invalid email or password"));
            });
        }

        /**
         * UPDATE USER
         */
        public void updateUser(@NonNull User user, @Nullable DatabaseCallback<Void> callback) {
            writeData(USERS_PATH + "/" + user.getUid(), user, callback);
        }

        // -------------------------------------------------
// GOAL SECTION  (MATCHES YOUR Goal MODEL)
// -------------------------------------------------

        private String generateGoalId() {
            return databaseReference.child(GOALS_PATH).push().getKey();
        }

        public void createNewGoal(@NonNull final Goal goal,
                                  @Nullable final DatabaseCallback<Void> callback) {

            // לוודא שיש userId
            if (goal.getUserId() == null || goal.getUserId().trim().isEmpty()) {
                if (callback != null) callback.onFailed(new Exception("Goal userId is null"));
                return;
            }

            // אם id ריק — ניצור pushId
            if (goal.getId() == null || goal.getId().trim().isEmpty()) {
                String newId = generateGoalId();
                if (newId == null) {
                    if (callback != null) callback.onFailed(new Exception("Goal id is null"));
                    return;
                }
                goal.setId(newId);
            }

            String path = GOALS_PATH + "/" + goal.getUserId() + "/" + goal.getId();
            writeData(path, goal, callback);
        }

        public void getGoal(@NonNull final String uid,
                            @NonNull String goalId,
                            @NonNull final DatabaseCallback<Goal> callback) {

            getData(GOALS_PATH + "/" + uid + "/" + goalId, Goal.class, callback);
        }

        public void getGoalList(@NonNull final String uid,
                                @NonNull final DatabaseCallback<List<Goal>> callback) {

            getDataList(GOALS_PATH + "/" + uid, Goal.class, callback);
        }

        public void deleteGoal(@NonNull final String uid,
                               @NonNull String goalId,
                               @Nullable final DatabaseCallback<Void> callback) {

            deleteData(GOALS_PATH + "/" + uid + "/" + goalId, callback);
        }


        // -------------------------------------------------
        // INCOME SECTION
        // -------------------------------------------------

        private String generateIncomeId() {
            return databaseReference.child(INCOMES_PATH).push().getKey();
        }

        public void newIncome(@NonNull final Income income,
                              @Nullable final DatabaseCallback<Void> callback) {

            if (income.getUserId() == null) {
                if (callback != null) callback.onFailed(new Exception("Income userId is null"));
                return;
            }

            if (income.getId() == null) {
                String newId = generateIncomeId();
                income.setId(newId);
            }

            String path = INCOMES_PATH + "/" + income.getUserId() + "/" + income.getId();
            writeData(path, income, callback);
        }

        public void getIncomeList(@NonNull String uid,
                                  @NonNull final DatabaseCallback<List<Income>> callback) {

            getDataList(INCOMES_PATH + "/" + uid, Income.class, callback);
        }

        public void deleteIncome(@NonNull String uid,
                                 @NonNull final String incomeId,
                                 @Nullable final DatabaseCallback<Void> callback) {

            deleteData(INCOMES_PATH + "/" + uid + "/" + incomeId, callback);
        }

        // -------------------------------------------------
        // EXPENSE SECTION
        // -------------------------------------------------

        private String generateExpenseId() {
            return databaseReference.child(EXPENSES_PATH).push().getKey();
        }

        /**
         * יצירת הוצאה חדשה
         */
        public void createNewExpense(@NonNull final Expense expense,
                                     @Nullable final DatabaseCallback<Void> callback) {

            if (expense.getUserId() == null) {
                if (callback != null) callback.onFailed(new Exception("Expense userId is null"));
                return;
            }

            if (expense.getId() == null || expense.getId().trim().isEmpty()) {
                String newId = generateExpenseId();
                expense.setId(newId);
            }

            String path = EXPENSES_PATH + "/" + expense.getUserId() + "/" + expense.getId();
            writeData(path, expense, callback);
        }

        /**
         * alias אם תרצה שם קצר יותר
         */
        public void newExpense(@NonNull final Expense expense,
                               @Nullable final DatabaseCallback<Void> callback) {
            createNewExpense(expense, callback);
        }

        /**
         * קבלת הוצאה בודדת
         */
        public void getExpense(@NonNull String uid,
                               @NonNull String expenseId,
                               @NonNull final DatabaseCallback<Expense> callback) {

            getData(EXPENSES_PATH + "/" + uid + "/" + expenseId, Expense.class, callback);
        }

        /**
         * כל ההוצאות של משתמש
         */
        public void getExpenseList(@NonNull final String uid,
                                   @NonNull final DatabaseCallback<List<Expense>> callback) {

            getDataList(EXPENSES_PATH + "/" + uid, Expense.class, callback);
        }

        /**
         * מחיקת הוצאה
         */
        public void deleteExpense(@NonNull final String uid,
                                  @NonNull final String expenseId,
                                  @Nullable final DatabaseCallback<Void> callback) {

            deleteData(EXPENSES_PATH + "/" + uid + "/" + expenseId, callback);
        }
        // -------------------------------------------------
    // ALERTS SECTION  (MATCHES YOUR Alert MODEL)
    // -------------------------------------------------

        private static final String ALERTS_PATH = "alerts";

        /**
         * יצירת התראה חדשה
         */
        public void writeAlert(@NonNull Alert alert,
                               @Nullable DatabaseCallback<Void> callback) {

            if (alert.getUid() == null) {
                if (callback != null) callback.onFailed(new Exception("Alert uid is null"));
                return;
            }

            // אם id ריק — ניצור חדש
            if (alert.getId() == null || alert.getId().isEmpty()) {
                alert.setId(String.valueOf(System.currentTimeMillis()));
            }

            String path = ALERTS_PATH + "/" + alert.getUid() + "/" + alert.getId();
            writeData(path, alert, callback);
        }


        /**
         * שליפת כל ההתראות של משתמש
         */
        public void getAlertsForUser(@NonNull String userId,
                                     @NonNull DatabaseCallback<List<Alert>> callback) {

            getDataList(ALERTS_PATH + "/" + userId, Alert.class, callback);
        }


        /**
         * מחיקת התראה
         */
        public void deleteAlert(@NonNull String userId,
                                @NonNull String alertId,
                                @Nullable DatabaseCallback<Void> callback) {

            deleteData(ALERTS_PATH + "/" + userId + "/" + alertId, callback);
        }


        /**
         * סימון התראה כ־resolved = true
         */
        public void resolveAlert(@NonNull String userId,
                                 @NonNull Alert alert,
                                 @Nullable DatabaseCallback<Void> callback) {

            alert.setResolved(true);
            writeData(ALERTS_PATH + "/" + userId + "/" + alert.getId(), alert, callback);
        }
        // -------------------------------------------------
// UPDATE SECTION (חסר בפרויקט שלך כרגע)
// -------------------------------------------------

        public void updateExpense(@NonNull Expense expense,
                                  @Nullable DatabaseCallback<Void> callback) {
            if (expense.getUserId() == null || expense.getId() == null) {
                if (callback != null) callback.onFailed(new Exception("Expense userId/id is null"));
                return;
            }
            String path = EXPENSES_PATH + "/" + expense.getUserId() + "/" + expense.getId();
            writeData(path, expense, callback);
        }

        public void updateIncome(@NonNull Income income,
                                 @Nullable DatabaseCallback<Void> callback) {
            if (income.getUserId() == null || income.getId() == null) {
                if (callback != null) callback.onFailed(new Exception("Income userId/id is null"));
                return;
            }
            String path = INCOMES_PATH + "/" + income.getUserId() + "/" + income.getId();
            writeData(path, income, callback);
        }

        public void updateGoal(@NonNull Goal goal,
                               @Nullable DatabaseCallback<Void> callback) {
            if (goal.getUserId() == null || goal.getId() == null) {
                if (callback != null) callback.onFailed(new Exception("Goal userId/id is null"));
                return;
            }
            String path = GOALS_PATH + "/" + goal.getUserId() + "/" + goal.getId();
            writeData(path, goal, callback);
        }

// -------------------------------------------------
// DATE-RANGE QUERIES (לסיכומים אמיתיים ומהירים)
// עובד כי במודלים שלך יש date (long)
// -------------------------------------------------

        public void getExpenseListBetween(@NonNull String uid,
                                          long fromMillis,
                                          long toMillis,
                                          @NonNull DatabaseCallback<List<Expense>> callback) {

            readData(EXPENSES_PATH + "/" + uid)
                    .orderByChild("date")
                    .startAt(fromMillis)
                    .endAt(toMillis)
                    .get()
                    .addOnCompleteListener(task -> {
                        if (!task.isSuccessful()) {
                            callback.onFailed(task.getException());
                            return;
                        }
                        List<Expense> list = new ArrayList<>();
                        for (DataSnapshot ds : task.getResult().getChildren()) {
                            Expense e = ds.getValue(Expense.class);
                            if (e != null) list.add(e);
                        }
                        callback.onCompleted(list);
                    });
        }

        public void getIncomeListBetween(@NonNull String uid,
                                         long fromMillis,
                                         long toMillis,
                                         @NonNull DatabaseCallback<List<Income>> callback) {

            readData(INCOMES_PATH + "/" + uid)
                    .orderByChild("date")
                    .startAt(fromMillis)
                    .endAt(toMillis)
                    .get()
                    .addOnCompleteListener(task -> {
                        if (!task.isSuccessful()) {
                            callback.onFailed(task.getException());
                            return;
                        }
                        List<Income> list = new ArrayList<>();
                        for (DataSnapshot ds : task.getResult().getChildren()) {
                            Income i = ds.getValue(Income.class);
                            if (i != null) list.add(i);
                        }
                        callback.onCompleted(list);
                    });
        }

        // ==================================================
// NO-INDEX QUERIES (works without Firebase .indexOn)
// ==================================================
        public void getExpenseListBetweenNoIndex(@NonNull String uid, long from, long to,
                                                 @NonNull DatabaseCallback<List<Expense>> callback) {
            databaseReference.child(EXPENSES_PATH).child(uid)
                    .addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot snapshot) {
                            List<Expense> list = new ArrayList<>();

                            for (DataSnapshot s : snapshot.getChildren()) {
                                Expense e = s.getValue(Expense.class);
                                if (e == null) continue;

                                // אם id לא נשמר במודל, ניקח מה-key
                                if (e.getId() == null || e.getId().isEmpty()) {
                                    e.setId(s.getKey());
                                }

                                // ✅ קריאה "חזקה" של date (Long / Double / String)
                                long d = 0L;
                                Object rawDate = s.child("date").getValue();
                                if (rawDate instanceof Long) {
                                    d = (Long) rawDate;
                                } else if (rawDate instanceof Double) {
                                    d = ((Double) rawDate).longValue();
                                } else if (rawDate instanceof String) {
                                    try { d = Long.parseLong((String) rawDate); } catch (Exception ignored) {}
                                } else {
                                    d = e.getDate(); // fallback
                                }

                                // אם עדיין 0 (דאטה ישנה) — אפשר לבחור:
                                // 1) לכלול בכל זאת בתקופה (כדי שלא ייעלם מהדשבורד)
                                // 2) או להצמיד ל"עכשיו" רק לצורך הצגה
                                if (d <= 0) {
                                    d = System.currentTimeMillis();
                                    e.setDate(d);
                                }

                                if (d >= from && d <= to) list.add(e);
                            }

                            // מיון מהחדש לישן
                            list.sort((a, b) -> Long.compare(b.getDate(), a.getDate()));
                            callback.onCompleted(list);
                        }

                        @Override
                        public void onCancelled(@NonNull DatabaseError error) {
                            callback.onFailed(error.toException());
                        }
                    });
        }

        public void getIncomeListBetweenNoIndex(@NonNull String uid, long from, long to,
                                                @NonNull DatabaseCallback<List<Income>> callback) {
            databaseReference.child(INCOMES_PATH).child(uid)
                    .addListenerForSingleValueEvent(new ValueEventListener() {
                        @Override
                        public void onDataChange(@NonNull DataSnapshot snapshot) {
                            List<Income> list = new ArrayList<>();

                            for (DataSnapshot s : snapshot.getChildren()) {
                                Income i = s.getValue(Income.class);
                                if (i == null) continue;

                                if (i.getId() == null || i.getId().isEmpty()) {
                                    i.setId(s.getKey());
                                }

                                // ✅ קריאה "חזקה" של date (Long / Double / String)
                                long d = 0L;
                                Object rawDate = s.child("date").getValue();

                                if (rawDate instanceof Long) {
                                    d = (Long) rawDate;
                                } else if (rawDate instanceof Double) {
                                    d = ((Double) rawDate).longValue();
                                } else if (rawDate instanceof String) {
                                    try { d = Long.parseLong((String) rawDate); } catch (Exception ignored) {}
                                } else {
                                    d = i.getDate(); // fallback
                                }

                                // אם עדיין 0 (דאטה ישנה) — להצמיד ל"עכשיו" כדי שלא ייעלם
                                if (d <= 0) {
                                    d = System.currentTimeMillis();
                                    i.setDate(d);
                                }

                                if (d >= from && d <= to) list.add(i);
                            }

                            list.sort((a, b) -> Long.compare(b.getDate(), a.getDate()));
                            callback.onCompleted(list);
                        }

                        @Override
                        public void onCancelled(@NonNull DatabaseError error) {
                            callback.onFailed(error.toException());
                        }
                    });
        }

        // -------------------------------------------------
// CATEGORIES SECTION (TYPE SUPPORT)
// -------------------------------------------------
        private static final String CATEGORIES_PATH = "categories";

        private String generateCategoryId() {
            return databaseReference.child(CATEGORIES_PATH).push().getKey();
        }

        public void createOrUpdateCategory(@NonNull String uid,
                                           @NonNull Category category,
                                           @Nullable DatabaseCallback<Void> callback) {

            if (uid.trim().isEmpty()) {
                if (callback != null)
                    callback.onFailed(new Exception("Category uid empty"));
                return;
            }

            if (category.getId() == null || category.getId().trim().isEmpty()) {
                String id = generateCategoryId();
                if (id == null) {
                    if (callback != null)
                        callback.onFailed(new Exception("Category id null"));
                    return;
                }
                category.setId(id);
            }

            // חשוב — שומרים לפי type
            String path = CATEGORIES_PATH + "/"
                    + uid + "/"
                    + category.getType() + "/"
                    + category.getId();

            writeData(path, category, callback);
        }

        public void getCategoryList(@NonNull String uid,
                                    @NonNull String type,
                                    @NonNull DatabaseCallback<List<Category>> callback) {

            getDataList(
                    CATEGORIES_PATH + "/" + uid + "/" + type,
                    Category.class,
                    callback
            );
        }

        public void deleteCategory(@NonNull String uid,
                                   @NonNull Category category,
                                   @Nullable DatabaseCallback<Void> callback) {

            String path = CATEGORIES_PATH + "/"
                    + uid + "/"
                    + category.getType() + "/"
                    + category.getId();

            deleteData(path, callback);
        }




        // -------------------------------------------------
// INCOME SINGLE GET (למצב עריכה)
// -------------------------------------------------
        public void getIncome(@NonNull String uid,
                              @NonNull String incomeId,
                              @NonNull final DatabaseCallback<Income> callback) {
            getData(INCOMES_PATH + "/" + uid + "/" + incomeId, Income.class, callback);
        }

        // ==================================================
        // FAMILY MODE SECTION
        // ==================================================

        private static final String FAMILIES_PATH = "families";

        // --------------------------------------------------
        // Generate a random 6-character alphanumeric code
        // --------------------------------------------------
        private String generateFamilyCode() {
            String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no O/0, I/1 to avoid confusion
            StringBuilder sb = new StringBuilder(6);
            java.util.Random rng = new java.util.Random();
            for (int i = 0; i < 6; i++) {
                sb.append(chars.charAt(rng.nextInt(chars.length())));
            }
            return sb.toString();
        }

        /**
         * Creates a new family. The calling user automatically becomes owner + parent member.
         * Also updates the user record (familyId, familyRole).
         *
         * @param familyName  Human-readable family name chosen by creator.
         * @param ownerUid    UID of the creating user.
         * @param ownerName   Display name of the creating user.
         * @param callback    Returns the new familyId on success.
         */
        public void createFamily(@NonNull String familyName,
                                 @NonNull String ownerUid,
                                 @NonNull String ownerName,
                                 @NonNull DatabaseCallback<String> callback) {

            String familyId   = databaseReference.child(FAMILIES_PATH).push().getKey();
            String familyCode = generateFamilyCode();

            if (familyId == null) {
                callback.onFailed(new Exception("Failed to generate family ID"));
                return;
            }

            long now = System.currentTimeMillis();

            FamilyMember ownerMember = new FamilyMember(ownerUid, ownerName, Family.ROLE_PARENT, now);

            Family family = new Family(familyId, familyName, familyCode, ownerUid, now);
            family.getMembers().put(ownerUid, ownerMember);

            // Write family node
            writeData(FAMILIES_PATH + "/" + familyId, family, new DatabaseCallback<Void>() {
                @Override
                public void onCompleted(Void object) {
                    // Also stamp familyId + role onto the user record
                    updateUserFamilyInfo(ownerUid, familyId, Family.ROLE_PARENT, new DatabaseCallback<Void>() {
                        @Override
                        public void onCompleted(Void o) { callback.onCompleted(familyId); }
                        @Override
                        public void onFailed(Exception e) { callback.onFailed(e); }
                    });
                }
                @Override
                public void onFailed(Exception e) { callback.onFailed(e); }
            });
        }

        /**
         * Looks up a family by its 6-char invite code (case-insensitive scan).
         */
        public void getFamilyByCode(@NonNull String code,
                                    @NonNull DatabaseCallback<Family> callback) {
            String upperCode = code.trim().toUpperCase();
            readData(FAMILIES_PATH).get().addOnCompleteListener(task -> {
                if (!task.isSuccessful()) {
                    callback.onFailed(task.getException());
                    return;
                }
                for (DataSnapshot ds : task.getResult().getChildren()) {
                    String storedCode = ds.child("familyCode").getValue(String.class);
                    if (storedCode != null && upperCode.equals(storedCode)) {
                        Family f = ds.getValue(Family.class);
                        if (f != null) {
                            callback.onCompleted(f);
                            return;
                        }
                    }
                }
                callback.onFailed(new Exception("FAMILY_NOT_FOUND"));
            });
        }

        /**
         * Retrieves a family by its ID.
         */
        public void getFamilyById(@NonNull String familyId,
                                  @NonNull DatabaseCallback<Family> callback) {
            getData(FAMILIES_PATH + "/" + familyId, Family.class, callback);
        }

        /**
         * Joins a user to a family as a child (default role for joiners).
         * Updates both the family/members node and the user record.
         *
         * @param family      The family to join (obtained via getFamilyByCode).
         * @param uid         UID of the joining user.
         * @param displayName Display name of the joining user.
         * @param callback    Void on success.
         */
        public void joinFamily(@NonNull Family family,
                               @NonNull String uid,
                               @NonNull String displayName,
                               @NonNull DatabaseCallback<Void> callback) {

            long now = System.currentTimeMillis();
            FamilyMember member = new FamilyMember(uid, displayName, Family.ROLE_CHILD, now);

            // Write new member into family
            String memberPath = FAMILIES_PATH + "/" + family.getFamilyId() + "/members/" + uid;
            writeData(memberPath, member, new DatabaseCallback<Void>() {
                @Override
                public void onCompleted(Void o) {
                    updateUserFamilyInfo(uid, family.getFamilyId(), Family.ROLE_CHILD, callback);
                }
                @Override
                public void onFailed(Exception e) { callback.onFailed(e); }
            });
        }

        /**
         * Updates only the familyId and familyRole fields of a user record.
         */
        public void updateUserFamilyInfo(@NonNull String uid,
                                         @Nullable String familyId,
                                         @Nullable String familyRole,
                                         @Nullable DatabaseCallback<Void> callback) {
            Map<String, Object> updates = new HashMap<>();
            updates.put("familyId",   familyId);
            updates.put("familyRole", familyRole);
            databaseReference.child(USERS_PATH).child(uid)
                    .updateChildren(updates)
                    .addOnCompleteListener(task -> {
                        if (callback == null) return;
                        if (task.isSuccessful()) callback.onCompleted(null);
                        else callback.onFailed(task.getException());
                    });
        }

        /**
         * Returns all FamilyMember entries for a given family.
         */
        public void getFamilyMembers(@NonNull String familyId,
                                     @NonNull DatabaseCallback<List<FamilyMember>> callback) {
            getDataList(FAMILIES_PATH + "/" + familyId + "/members", FamilyMember.class, callback);
        }

        /**
         * Changes the role of an existing family member (parent <-> child).
         * Only the family owner / a parent should call this.
         */
        public void updateFamilyMemberRole(@NonNull String familyId,
                                           @NonNull String memberUid,
                                           @NonNull String newRole,
                                           @Nullable DatabaseCallback<Void> callback) {
            Map<String, Object> updates = new HashMap<>();
            updates.put("role", newRole);
            databaseReference.child(FAMILIES_PATH).child(familyId)
                    .child("members").child(memberUid)
                    .updateChildren(updates)
                    .addOnCompleteListener(task -> {
                        if (callback == null) return;
                        if (task.isSuccessful()) {
                            // Also sync familyRole in user record
                            updateUserFamilyInfo(memberUid, familyId, newRole, null);
                            callback.onCompleted(null);
                        } else {
                            callback.onFailed(task.getException());
                        }
                    });
        }

        /**
         * Removes a member from the family (both family/members node and user record).
         */
        public void removeFamilyMember(@NonNull String familyId,
                                       @NonNull String memberUid,
                                       @Nullable DatabaseCallback<Void> callback) {
            deleteData(FAMILIES_PATH + "/" + familyId + "/members/" + memberUid,
                    new DatabaseCallback<Void>() {
                        @Override
                        public void onCompleted(Void o) {
                            // Clear family info from user record
                            updateUserFamilyInfo(memberUid, null, null, callback);
                        }
                        @Override
                        public void onFailed(Exception e) {
                            if (callback != null) callback.onFailed(e);
                        }
                    });
        }

        /**
         * User leaves their own family.
         * If the leaving user is the only remaining member, deletes the whole family.
         */
        public void leaveFamily(@NonNull String familyId,
                                @NonNull String uid,
                                @Nullable DatabaseCallback<Void> callback) {
            getFamilyMembers(familyId, new DatabaseCallback<List<FamilyMember>>() {
                @Override
                public void onCompleted(List<FamilyMember> members) {
                    boolean isLastMember = (members == null || members.size() <= 1);
                    if (isLastMember) {
                        // Delete entire family
                        deleteData(FAMILIES_PATH + "/" + familyId, new DatabaseCallback<Void>() {
                            @Override
                            public void onCompleted(Void o) {
                                updateUserFamilyInfo(uid, null, null, callback);
                            }
                            @Override
                            public void onFailed(Exception e) {
                                if (callback != null) callback.onFailed(e);
                            }
                        });
                    } else {
                        removeFamilyMember(familyId, uid, callback);
                    }
                }
                @Override
                public void onFailed(Exception e) {
                    if (callback != null) callback.onFailed(e);
                }
            });
        }

        /**
         * Returns all User records for a list of UIDs (used by parents to load member profiles).
         * Calls callback once with the full list when all loads complete.
         */
        public void getUsersForFamily(@NonNull List<String> uids,
                                      @NonNull DatabaseCallback<List<User>> callback) {
            if (uids.isEmpty()) {
                callback.onCompleted(new ArrayList<>());
                return;
            }
            List<User> result = java.util.Collections.synchronizedList(new ArrayList<>());
            int[] pending = {uids.size()};

            for (String uid : uids) {
                getUser(uid, new DatabaseCallback<User>() {
                    @Override
                    public void onCompleted(User user) {
                        if (user != null) result.add(user);
                        synchronized (pending) {
                            pending[0]--;
                            if (pending[0] == 0) callback.onCompleted(new ArrayList<>(result));
                        }
                    }
                    @Override
                    public void onFailed(Exception e) {
                        synchronized (pending) {
                            pending[0]--;
                            if (pending[0] == 0) callback.onCompleted(new ArrayList<>(result));
                        }
                    }
                });
            }
        }

        /**
         * Fetches expenses for a specific member UID within a date range.
         * Used by parents to view family member spending.
         */
        public void getExpenseListForMember(@NonNull String memberUid,
                                            long from,
                                            long to,
                                            @NonNull DatabaseCallback<List<Expense>> callback) {
            getExpenseListBetweenNoIndex(memberUid, from, to, callback);
        }

        /**
         * Fetches incomes for a specific member UID within a date range.
         * Used by parents to view family member income.
         */
        public void getIncomeListForMember(@NonNull String memberUid,
                                           long from,
                                           long to,
                                           @NonNull DatabaseCallback<List<Income>> callback) {
            getIncomeListBetweenNoIndex(memberUid, from, to, callback);
        }

        /**
         * Sets the monthly family budget amount.
         * Stored at families/{familyId}/monthlyBudget
         */
        public void setFamilyBudget(@NonNull String familyId,
                                    double amount,
                                    @Nullable DatabaseCallback<Void> callback) {
            databaseReference.child(FAMILIES_PATH).child(familyId).child("monthlyBudget")
                    .setValue(amount)
                    .addOnCompleteListener(task -> {
                        if (callback == null) return;
                        if (task.isSuccessful()) callback.onCompleted(null);
                        else callback.onFailed(task.getException());
                    });
        }

        /**
         * Gets the monthly family budget amount.
         * Returns 0 if not set.
         */
        public void getFamilyBudget(@NonNull String familyId,
                                    @NonNull DatabaseCallback<Double> callback) {
            databaseReference.child(FAMILIES_PATH).child(familyId).child("monthlyBudget")
                    .get().addOnCompleteListener(task -> {
                        if (!task.isSuccessful()) {
                            callback.onFailed(task.getException());
                            return;
                        }
                        Double val = task.getResult().getValue(Double.class);
                        callback.onCompleted(val != null ? val : 0.0);
                    });
        }

        /**
         * Loads expenses for ALL members of a family within a date range.
         * Used for family budget tracking.
         */
        public void getAllFamilyExpenses(@NonNull String familyId,
                                        long from, long to,
                                        @NonNull DatabaseCallback<List<Expense>> callback) {
            getFamilyMembers(familyId, new DatabaseCallback<List<FamilyMember>>() {
                @Override
                public void onCompleted(List<FamilyMember> members) {
                    if (members == null || members.isEmpty()) {
                        callback.onCompleted(new ArrayList<>());
                        return;
                    }
                    List<Expense> allExpenses = java.util.Collections.synchronizedList(new ArrayList<>());
                    int[] pending = {members.size()};
                    for (FamilyMember m : members) {
                        getExpenseListForMember(m.getUid(), from, to, new DatabaseCallback<List<Expense>>() {
                            @Override
                            public void onCompleted(List<Expense> expenses) {
                                if (expenses != null) allExpenses.addAll(expenses);
                                synchronized (pending) {
                                    pending[0]--;
                                    if (pending[0] == 0) callback.onCompleted(new ArrayList<>(allExpenses));
                                }
                            }
                            @Override
                            public void onFailed(Exception e) {
                                synchronized (pending) {
                                    pending[0]--;
                                    if (pending[0] == 0) callback.onCompleted(new ArrayList<>(allExpenses));
                                }
                            }
                        });
                    }
                }
                @Override
                public void onFailed(Exception e) { callback.onFailed(e); }
            });
        }

        /**
         * Loads incomes for ALL members of a family within a date range.
         */
        public void getAllFamilyIncomes(@NonNull String familyId,
                                       long from, long to,
                                       @NonNull DatabaseCallback<List<Income>> callback) {
            getFamilyMembers(familyId, new DatabaseCallback<List<FamilyMember>>() {
                @Override
                public void onCompleted(List<FamilyMember> members) {
                    if (members == null || members.isEmpty()) {
                        callback.onCompleted(new ArrayList<>());
                        return;
                    }
                    List<Income> allIncomes = java.util.Collections.synchronizedList(new ArrayList<>());
                    int[] pending = {members.size()};
                    for (FamilyMember m : members) {
                        getIncomeListForMember(m.getUid(), from, to, new DatabaseCallback<List<Income>>() {
                            @Override
                            public void onCompleted(List<Income> incomes) {
                                if (incomes != null) allIncomes.addAll(incomes);
                                synchronized (pending) {
                                    pending[0]--;
                                    if (pending[0] == 0) callback.onCompleted(new ArrayList<>(allIncomes));
                                }
                            }
                            @Override
                            public void onFailed(Exception e) {
                                synchronized (pending) {
                                    pending[0]--;
                                    if (pending[0] == 0) callback.onCompleted(new ArrayList<>(allIncomes));
                                }
                            }
                        });
                    }
                }
                @Override   
                public void onFailed(Exception e) { callback.onFailed(e); }
            });
        }






    }
