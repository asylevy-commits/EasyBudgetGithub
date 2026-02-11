package com.nadav.easybudget.ui;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.firebase.auth.FirebaseAuth;
import com.nadav.easybudget.R;
import com.nadav.easybudget.model.Expense;
import com.nadav.easybudget.model.Income;
import com.nadav.easybudget.services.DatabaseService;

import java.io.File;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class pdf extends AppCompatActivity {

    private MaterialToolbar toolbar;
    private ChipGroup chipScope;
    private Chip chipAll, chipThisMonth, chipRange;
    private MaterialButton btnPickRange, btnExport, btnShare;
    private TextView tvRangeInfo, tvStatus;

    private Long fromMillis = null;
    private Long toMillis = null;

    private Uri lastPdfUri = null;
    private File lastPdfFile = null;

    private final SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", new Locale("he", "IL"));
    private final SimpleDateFormat sdfTime = new SimpleDateFormat("dd/MM/yyyy HH:mm", new Locale("he", "IL"));

    private static class Row {
        long date;
        String type;     // "expense" / "income"
        String title;
        String category;
        double amount;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pdf);

        toolbar = findViewById(R.id.toolbar);
        chipScope = findViewById(R.id.chipScope);
        chipAll = findViewById(R.id.chipAll);
        chipThisMonth = findViewById(R.id.chipThisMonth);
        chipRange = findViewById(R.id.chipRange);

        btnPickRange = findViewById(R.id.btnPickRange);
        btnExport = findViewById(R.id.btnExport);
        btnShare = findViewById(R.id.btnShare);

        tvRangeInfo = findViewById(R.id.tvRangeInfo);
        tvStatus = findViewById(R.id.tvStatus);

        setSupportActionBar(toolbar);
        toolbar.setNavigationIcon(R.drawable.back);
        toolbar.setNavigationOnClickListener(v -> finish());

        // ✅ הכי יציב: מאזינים לכל Chip בנפרד
        chipAll.setOnClickListener(v -> {
            fromMillis = null;
            toMillis = null;
            applyScopeUI();
        });

        chipThisMonth.setOnClickListener(v -> {
            long[] range = getThisMonthRange();
            fromMillis = range[0];
            toMillis = range[1];
            applyScopeUI();
        });

        chipRange.setOnClickListener(v -> {
            // טווח - ערכים יתמלאו רק אחרי picker
            fromMillis = null;
            toMillis = null;
            applyScopeUI();
        });

        btnPickRange.setOnClickListener(v -> openRangePicker());
        btnExport.setOnClickListener(v -> exportPdf());
        btnShare.setOnClickListener(v -> shareLastPdf());

        // ✅ מצב התחלתי
        applyScopeUI();
    }

    private void applyScopeUI() {
        if (chipAll.isChecked()) {
            btnPickRange.setVisibility(View.GONE);
            tvRangeInfo.setVisibility(View.GONE);
            tvRangeInfo.setText("");
            return;
        }

        if (chipThisMonth.isChecked()) {
            btnPickRange.setVisibility(View.GONE);
            tvRangeInfo.setVisibility(View.VISIBLE);
            if (fromMillis == null || toMillis == null) {
                long[] range = getThisMonthRange();
                fromMillis = range[0];
                toMillis = range[1];
            }
            tvRangeInfo.setText("חודש נוכחי: " + sdf.format(fromMillis) + " - " + sdf.format(toMillis));
            return;
        }

        // chipRange
        btnPickRange.setVisibility(View.VISIBLE);
        tvRangeInfo.setVisibility(View.VISIBLE);

        if (fromMillis != null && toMillis != null) {
            tvRangeInfo.setText("טווח: " + sdf.format(fromMillis) + " - " + sdf.format(toMillis));
        } else {
            tvRangeInfo.setText("בחר טווח תאריכים");
        }
    }

    private void openRangePicker() {
        MaterialDatePicker.Builder<androidx.core.util.Pair<Long, Long>> builder =
                MaterialDatePicker.Builder.dateRangePicker();
        builder.setTitleText("בחר טווח לייצוא");
        MaterialDatePicker<androidx.core.util.Pair<Long, Long>> picker = builder.build();

        picker.addOnPositiveButtonClickListener(sel -> {
            if (sel == null) return;
            fromMillis = sel.first;
            toMillis = sel.second;
            if (toMillis != null) toMillis = toMillis + (24L * 60 * 60 * 1000 - 1);

            applyScopeUI(); // ✅ מעדכן UI ישר
        });

        picker.show(getSupportFragmentManager(), "rangePickerPdf");
    }

    private void exportPdf() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            setStatus("שגיאה: משתמש לא מחובר");
            return;
        }

        // אם המשתמש בחר טווח אבל לא בחר בפועל תאריכים
        if (chipRange.isChecked() && (fromMillis == null || toMillis == null)) {
            setStatus("בחר טווח תאריכים לפני יצוא");
            return;
        }

        btnExport.setEnabled(false);
        btnShare.setEnabled(false);
        setStatus("טוען נתונים מ-Firebase...");

        final List<Expense> expenses = new ArrayList<>();
        final List<Income> incomes = new ArrayList<>();
        final boolean[] done = {false, false};

        DatabaseService.DatabaseCallback<List<Expense>> expCb = new DatabaseService.DatabaseCallback<List<Expense>>() {
            @Override public void onCompleted(List<Expense> list) {
                if (list != null) expenses.addAll(filterExpenses(list));
                done[0] = true;
                maybeBuild(uid, expenses, incomes, done);
            }
            @Override public void onFailed(Exception e) {
                done[0] = true;
                maybeBuild(uid, expenses, incomes, done);
            }
        };

        DatabaseService.DatabaseCallback<List<Income>> incCb = new DatabaseService.DatabaseCallback<List<Income>>() {
            @Override public void onCompleted(List<Income> list) {
                if (list != null) incomes.addAll(filterIncomes(list));
                done[1] = true;
                maybeBuild(uid, expenses, incomes, done);
            }
            @Override public void onFailed(Exception e) {
                done[1] = true;
                maybeBuild(uid, expenses, incomes, done);
            }
        };

        // נטען הכל ואז נסנן מקומית לפי from/to (יציב מול כל מבנה DB)
        DatabaseService.getInstance().getExpenseList(uid, expCb);
        DatabaseService.getInstance().getIncomeList(uid, incCb);
    }

    private void maybeBuild(String uid, List<Expense> expenses, List<Income> incomes, boolean[] done) {
        if (!done[0] || !done[1]) return;

        setStatus("מכין PDF...");
        try {
            List<Row> rows = mergeRows(expenses, incomes);
            rows.sort((a, b) -> Long.compare(b.date, a.date));

            double totalIncome = 0;
            double totalExpense = 0;
            for (Row r : rows) {
                if ("income".equals(r.type)) totalIncome += Math.abs(r.amount);
                else totalExpense += Math.abs(r.amount);
            }
            double net = totalIncome - totalExpense;

            String title = buildTitle();

            PdfDocument doc = new PdfDocument();

            final int pageW = 595; // A4
            final int pageH = 842;
            final int margin = 36;

            Paint header = new Paint(Paint.ANTI_ALIAS_FLAG);
            header.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            header.setTextSize(18f);

            Paint sub = new Paint(Paint.ANTI_ALIAS_FLAG);
            sub.setTextSize(12f);

            Paint bold = new Paint(Paint.ANTI_ALIAS_FLAG);
            bold.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            bold.setTextSize(12f);

            Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
            text.setTextSize(11f);

            Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
            line.setStrokeWidth(1f);

            int y = margin;

            int pageNumber = 1;
            PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create());
            Canvas c = page.getCanvas();

            // Header
            c.drawText("EasyBudget — דו\"ח PDF", margin, y, header); y += 26;
            c.drawText(title, margin, y, sub); y += 18;

            String userLine = "משתמש: " + safe(
                    FirebaseAuth.getInstance().getCurrentUser() != null
                            ? FirebaseAuth.getInstance().getCurrentUser().getEmail()
                            : uid,
                    uid
            );
            c.drawText(userLine, margin, y, sub); y += 18;

            c.drawText("נוצר בתאריך: " + sdfTime.format(System.currentTimeMillis()), margin, y, sub); y += 22;

            // Summary
            c.drawLine(margin, y, pageW - margin, y, line); y += 18;
            c.drawText("סיכום:", margin, y, bold); y += 18;
            c.drawText("סה\"כ הכנסות: ₪" + fmt(totalIncome), margin, y, text); y += 16;
            c.drawText("סה\"כ הוצאות: ₪" + fmt(totalExpense), margin, y, text); y += 16;
            c.drawText("יתרה נטו: ₪" + fmt(net), margin, y, bold); y += 22;
            c.drawLine(margin, y, pageW - margin, y, line); y += 18;

            // Table header
            int colDate = margin;
            int colType = margin + 95;
            int colCat  = margin + 170;
            int colTitle= margin + 300;
            int colAmt  = pageW - margin - 10;

            c.drawText("תאריך", colDate, y, bold);
            c.drawText("סוג", colType, y, bold);
            c.drawText("קטגוריה/מקור", colCat, y, bold);
            c.drawText("כותרת", colTitle, y, bold);
            c.drawText("סכום", colAmt - 30, y, bold);
            y += 10;
            c.drawLine(margin, y, pageW - margin, y, line);
            y += 18;

            int rowH = 16;
            for (int i = 0; i < rows.size(); i++) {
                Row r = rows.get(i);

                if (y > pageH - margin - 30) {
                    // footer
                    c.drawLine(margin, pageH - margin, pageW - margin, pageH - margin, line);
                    c.drawText("עמוד " + pageNumber, pageW - margin - 60, pageH - margin + 18, sub);

                    doc.finishPage(page);

                    pageNumber++;
                    page = doc.startPage(new PdfDocument.PageInfo.Builder(pageW, pageH, pageNumber).create());
                    c = page.getCanvas();
                    y = margin;

                    // mini header
                    c.drawText("EasyBudget — דו\"ח PDF", margin, y, bold); y += 18;
                    c.drawText(title, margin, y, sub); y += 18;

                    c.drawLine(margin, y, pageW - margin, y, line); y += 18;

                    c.drawText("תאריך", colDate, y, bold);
                    c.drawText("סוג", colType, y, bold);
                    c.drawText("קטגוריה/מקור", colCat, y, bold);
                    c.drawText("כותרת", colTitle, y, bold);
                    c.drawText("סכום", colAmt - 30, y, bold);
                    y += 10;
                    c.drawLine(margin, y, pageW - margin, y, line);
                    y += 18;
                }

                String d = r.date > 0 ? sdf.format(r.date) : "";
                String type = "income".equals(r.type) ? "הכנסה" : "הוצאה";
                String cat = safe(r.category, "אחר");
                String ttl = safe(r.title, "");
                String amt = ("income".equals(r.type) ? "+₪" : "-₪") + fmt(Math.abs(r.amount));

                c.drawText(d, colDate, y, text);
                c.drawText(type, colType, y, text);
                c.drawText(cut(cat, 18), colCat, y, text);
                c.drawText(cut(ttl, 22), colTitle, y, text);

                float amtW = text.measureText(amt);
                c.drawText(amt, colAmt - amtW, y, text);

                y += rowH;
            }

            // last footer
            c.drawLine(margin, pageH - margin, pageW - margin, pageH - margin, line);
            c.drawText("עמוד " + pageNumber, pageW - margin - 60, pageH - margin + 18, sub);

            doc.finishPage(page);

            SaveResult res = savePdfToDownloads(doc, "EasyBudget_Report_" + System.currentTimeMillis() + ".pdf");
            doc.close();

            lastPdfUri = res.uri;
            lastPdfFile = res.file;

            setStatus("✅ נוצר PDF בהצלחה: " + res.displayText);
            btnShare.setEnabled(true);

        } catch (Exception e) {
            setStatus("שגיאה ביצירת PDF: " + e.getMessage());
        } finally {
            btnExport.setEnabled(true);
        }
    }

    // --- SAVE: MediaStore (API29+) / Downloads (<=28) ---
    private static class SaveResult {
        Uri uri;
        File file;
        String displayText;
    }

    private SaveResult savePdfToDownloads(PdfDocument doc, String fileName) throws Exception {
        SaveResult r = new SaveResult();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentResolver resolver = getContentResolver();

            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
            values.put(MediaStore.Downloads.MIME_TYPE, "application/pdf");
            values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/EasyBudget");

            Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new Exception("לא ניתן ליצור קובץ ב-Downloads");

            OutputStream os = resolver.openOutputStream(uri);
            if (os == null) throw new Exception("לא ניתן לפתוח OutputStream");

            doc.writeTo(os);
            os.flush();
            os.close();

            r.uri = uri;
            r.displayText = "Downloads/EasyBudget/" + fileName;
            return r;
        }

        // API 28 ומטה
        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "EasyBudget");
        if (!dir.exists()) dir.mkdirs();

        File file = new File(dir, fileName);

        java.io.FileOutputStream fos = new java.io.FileOutputStream(file);
        doc.writeTo(fos);
        fos.flush();
        fos.close();

        r.file = file;
        r.displayText = file.getAbsolutePath();
        return r;
    }

    private void shareLastPdf() {
        try {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("application/pdf");

            if (lastPdfUri != null) {
                share.putExtra(Intent.EXTRA_STREAM, lastPdfUri);
                share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(share, "שיתוף PDF"));
                return;
            }

            if (lastPdfFile != null && lastPdfFile.exists()) {
                Uri uri = FileProvider.getUriForFile(
                        this,
                        getPackageName() + ".provider",
                        lastPdfFile
                );
                share.putExtra(Intent.EXTRA_STREAM, uri);
                share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(share, "שיתוף PDF"));
            }
        } catch (Exception e) {
            setStatus("שגיאה בשיתוף: " + e.getMessage());
        }
    }

    // --- helpers ---
    private List<Expense> filterExpenses(List<Expense> list) {
        if (fromMillis == null || toMillis == null) return list;
        List<Expense> out = new ArrayList<>();
        for (Expense e : list) {
            if (e == null) continue;
            long d = e.getDate();
            if (d >= fromMillis && d <= toMillis) out.add(e);
        }
        return out;
    }

    private List<Income> filterIncomes(List<Income> list) {
        if (fromMillis == null || toMillis == null) return list;
        List<Income> out = new ArrayList<>();
        for (Income i : list) {
            if (i == null) continue;
            long d = i.getDate();
            if (d >= fromMillis && d <= toMillis) out.add(i);
        }
        return out;
    }

    private List<Row> mergeRows(List<Expense> expenses, List<Income> incomes) {
        List<Row> rows = new ArrayList<>();
        for (Expense e : expenses) {
            if (e == null) continue;
            Row r = new Row();
            r.date = e.getDate();
            r.type = "expense";
            r.title = safe(e.getTitle(), "הוצאה");
            r.category = safe(e.getCategory(), "אחר");
            r.amount = Math.abs(e.getAmount());
            rows.add(r);
        }
        for (Income i : incomes) {
            if (i == null) continue;
            Row r = new Row();
            r.date = i.getDate();
            r.type = "income";
            r.title = safe(i.getSource(), "הכנסה");
            r.category = safe(i.getSource(), "אחר");
            r.amount = Math.abs(i.getAmount());
            rows.add(r);
        }
        return rows;
    }

    private String buildTitle() {
        if (chipAll.isChecked()) return "כל הנתונים";
        if (chipThisMonth.isChecked()) {
            long[] r = getThisMonthRange();
            return "חודש נוכחי (" + sdf.format(r[0]) + " - " + sdf.format(r[1]) + ")";
        }
        if (fromMillis != null && toMillis != null) {
            return "טווח (" + sdf.format(fromMillis) + " - " + sdf.format(toMillis) + ")";
        }
        return "טווח";
    }

    private long[] getThisMonthRange() {
        Calendar c1 = Calendar.getInstance();
        c1.set(Calendar.DAY_OF_MONTH, 1);
        c1.set(Calendar.HOUR_OF_DAY, 0);
        c1.set(Calendar.MINUTE, 0);
        c1.set(Calendar.SECOND, 0);
        c1.set(Calendar.MILLISECOND, 0);

        Calendar c2 = (Calendar) c1.clone();
        c2.add(Calendar.MONTH, 1);
        c2.add(Calendar.MILLISECOND, -1);

        return new long[]{c1.getTimeInMillis(), c2.getTimeInMillis()};
    }

    private String safe(String s, String fallback) {
        if (s == null) return fallback;
        String t = s.trim();
        return t.isEmpty() ? fallback : t;
    }

    private String fmt(double v) {
        long round = Math.round(v);
        return String.valueOf(round);
    }

    private String cut(String s, int max) {
        if (s == null) return "";
        if (s.length() <= max) return s;
        return s.substring(0, Math.max(0, max - 1)) + "…";
    }

    private void setStatus(String s) {
        tvStatus.setText(s == null ? "" : s);
    }
}
