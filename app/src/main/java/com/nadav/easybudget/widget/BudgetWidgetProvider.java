package com.nadav.easybudget.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.widget.RemoteViews;

import androidx.annotation.NonNull;

import com.nadav.easybudget.R;
import com.nadav.easybudget.ui.MainActivity;

public class BudgetWidgetProvider extends AppWidgetProvider {

    public static void requestUpdate(@NonNull Context context) {
        Intent intent = new Intent(context, BudgetWidgetProvider.class);
        intent.setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
        context.sendBroadcast(intent);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId);
        }
    }

    private void updateAppWidget(@NonNull Context context,
                                 @NonNull AppWidgetManager appWidgetManager,
                                 int appWidgetId) {

        WidgetSummaryStore.Summary s = WidgetSummaryStore.read(context);

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_budget);

        views.setTextViewText(R.id.tvMonthExpenses, "₪" + format0(s.monthExpenses));
        views.setTextViewText(R.id.tvMonthIncomes, "₪" + format0(s.monthIncomes));
        views.setTextViewText(R.id.tvMonthBudget, "₪" + format0(s.monthBudget));
        views.setTextViewText(R.id.tvRemaining, "₪" + format0(s.remainingBudget()));

        String updated = s.updatedAtLabel();
        views.setTextViewText(R.id.tvUpdated, updated.isEmpty() ? "" : ("עודכן: " + updated));

        Intent i = new Intent(context, MainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(context, 0, i, flags);
        views.setOnClickPendingIntent(R.id.widgetRoot, pi);

        appWidgetManager.updateAppWidget(appWidgetId, views);
    }

    private String format0(double v) {
        long rounded = Math.round(v);
        return String.valueOf(rounded);
    }
}
