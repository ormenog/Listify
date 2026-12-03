package com.listify.app.widgets;

import android.content.Context;
import android.widget.RemoteViews;
import com.listify.app.R;
import org.json.JSONObject;

/** Widget "Progetto": conto alla rovescia prima dell'inizio, giorno corrente durante, avanzamento. */
public class ProjectWidgetProvider extends BaseWidgetProvider {

    private static boolean isDate(String s) {
        return s != null && s.matches("\\d{4}-\\d{2}-\\d{2}");
    }

    @Override
    RemoteViews build(Context c, int id, JSONObject snap) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_project);
        String projectId = WidgetStore.getConfig(c, id);
        JSONObject p = WidgetData.find(snap, "projects", projectId);
        if (snap == null || p == null) {
            rv.setTextViewText(R.id.widget_name, c.getString(snap == null ? Widgets.noData() : R.string.widget_project_missing));
            rv.setTextViewText(R.id.widget_label, "");
            rv.setTextViewText(R.id.widget_value, "—");
            rv.setProgressBar(R.id.widget_progress, 100, 0, false);
            rv.setTextViewText(R.id.widget_meta, "");
            rv.setOnClickPendingIntent(R.id.widget_root, Widgets.openApp(c, "/progetti", id * 16));
            return rv;
        }
        String today = WidgetData.todayKey();
        String start = p.optString("startDate", null), end = p.optString("endDate", null);
        int done = p.optInt("done"), total = p.optInt("total");
        int pct = total > 0 ? Math.round(done * 100f / total) : 0;
        String label = "", value;
        if (isDate(start) && today.compareTo(start) < 0) {
            int days = WidgetData.diffDays(today, start);
            label = "inizia";
            value = days == 1 ? "domani" : "tra " + days + " giorni";
        } else if (isDate(start) && isDate(end) && today.compareTo(end) <= 0) {
            value = "Giorno " + (WidgetData.diffDays(start, today) + 1);
            label = "di " + (WidgetData.diffDays(start, end) + 1);
        } else if ("done".equals(p.optString("status"))) {
            value = "Completato";
        } else {
            value = pct + "%";
        }
        rv.setTextViewText(R.id.widget_name, p.optString("name"));
        rv.setTextViewText(R.id.widget_label, label);
        rv.setTextViewText(R.id.widget_value, value);
        rv.setProgressBar(R.id.widget_progress, 100, pct, false);
        rv.setTextViewText(R.id.widget_meta, total > 0 ? done + " di " + total + " · " + pct + "%" : c.getString(R.string.widget_project_no_units));
        rv.setOnClickPendingIntent(R.id.widget_root, Widgets.openApp(c, "/progetti/" + p.optString("id"), id * 16));
        return rv;
    }
}
