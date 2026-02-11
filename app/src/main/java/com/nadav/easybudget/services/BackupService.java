package com.nadav.easybudget.services;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.FirebaseDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Backup & Restore without Room.
 * Exports user data from Firebase Realtime Database to a single JSON file (SAF Uri),
 * and can restore it back to the same Firebase paths.
 *
 * Paths included:
 * - expenses/{uid}
 * - incomes/{uid}
 * - goals/{uid}
 * - categories/{uid}
 * - alerts/{uid}
 * - user_settings/{uid}
 *
 * Notes:
 * - Restore will OVERWRITE the data under those paths for the current uid.
 * - Firebase offline persistence makes it usable offline too (writes sync later).
 */
public final class BackupService {

    public interface Callback {
        void onSuccess();
        void onError(@NonNull Exception e);
    }

    private static final String[] PATHS = new String[]{
            "expenses",
            "incomes",
            "goals",
            "categories",
            "alerts",
            "user_settings"
    };

    private BackupService() {}

    public static void exportToUri(@NonNull Context context,
                                   @NonNull Uri uri,
                                   @NonNull Callback callback) {

        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            callback.onError(new Exception("User not logged in"));
            return;
        }

        List<Task<DataSnapshot>> tasks = new ArrayList<>();
        for (String p : PATHS) {
            tasks.add(FirebaseDatabase.getInstance().getReference(p).child(uid).get());
        }

        Tasks.whenAllSuccess(tasks)
                .addOnSuccessListener(results -> {
                    try {
                        JSONObject root = new JSONObject();
                        root.put("schemaVersion", 1);
                        root.put("exportedAt", System.currentTimeMillis());
                        root.put("uid", uid);

                        JSONObject data = new JSONObject();

                        for (int i = 0; i < PATHS.length; i++) {
                            String path = PATHS[i];
                            Object obj = null;

                            Object r = results.get(i);
                            if (r instanceof DataSnapshot) {
                                DataSnapshot snap = (DataSnapshot) r;
                                obj = snap.getValue();
                            }

                            data.put(path, obj == null ? JSONObject.NULL : JSONObject.wrap(obj));
                        }

                        root.put("data", data);

                        writeTextToUri(context.getContentResolver(), uri, root.toString(2));
                        callback.onSuccess();
                    } catch (Exception e) {
                        callback.onError(e);
                    }
                })
                .addOnFailureListener(callback::onError);
    }

    public static void restoreFromUri(@NonNull Context context,
                                      @NonNull Uri uri,
                                      @NonNull Callback callback) {

        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            callback.onError(new Exception("User not logged in"));
            return;
        }

        try {
            String json = readTextFromUri(context.getContentResolver(), uri);
            JSONObject root = new JSONObject(json);

            JSONObject data = root.optJSONObject("data");
            if (data == null) {
                callback.onError(new Exception("Invalid backup file (missing data object)"));
                return;
            }

            List<Task<Void>> writes = new ArrayList<>();

            for (String path : PATHS) {
                Object node = data.opt(path);
                Object javaValue = (node == null || node == JSONObject.NULL) ? null : jsonToJava(node);

                Task<Void> t = FirebaseDatabase.getInstance()
                        .getReference(path)
                        .child(uid)
                        .setValue(javaValue);

                writes.add(t);
            }

            Tasks.whenAll(writes)
                    .addOnSuccessListener(unused -> callback.onSuccess())
                    .addOnFailureListener(callback::onError);

        } catch (Exception e) {
            callback.onError(e);
        }
    }

    // -----------------------------
    // SAF helpers
    // -----------------------------

    private static void writeTextToUri(@NonNull ContentResolver cr,
                                       @NonNull Uri uri,
                                       @NonNull String text) throws Exception {
        OutputStream os = cr.openOutputStream(uri, "wt");
        if (os == null) throw new Exception("Failed to open output stream");
        try {
            os.write(text.getBytes(StandardCharsets.UTF_8));
            os.flush();
        } finally {
            try { os.close(); } catch (Exception ignored) {}
        }
    }

    @NonNull
    private static String readTextFromUri(@NonNull ContentResolver cr,
                                          @NonNull Uri uri) throws Exception {
        InputStream is = cr.openInputStream(uri);
        if (is == null) throw new Exception("Failed to open input stream");
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
            return sb.toString();
        } finally {
            try { is.close(); } catch (Exception ignored) {}
        }
    }

    // -----------------------------
    // JSON -> Java conversion (for Firebase setValue)
    // -----------------------------

    private static Object jsonToJava(@NonNull Object obj) throws Exception {
        if (obj == JSONObject.NULL) return null;

        if (obj instanceof JSONObject) {
            JSONObject jo = (JSONObject) obj;
            Map<String, Object> map = new HashMap<>();
            JSONArray names = jo.names();
            if (names != null) {
                for (int i = 0; i < names.length(); i++) {
                    String key = names.getString(i);
                    Object v = jo.get(key);
                    map.put(key, jsonToJava(v));
                }
            }
            return map;
        }

        if (obj instanceof JSONArray) {
            JSONArray ja = (JSONArray) obj;
            List<Object> list = new ArrayList<>();
            for (int i = 0; i < ja.length(); i++) {
                list.add(jsonToJava(ja.get(i)));
            }
            return list;
        }

        // primitives (String, Boolean, Integer/Long/Double)
        return obj;
    }
}
