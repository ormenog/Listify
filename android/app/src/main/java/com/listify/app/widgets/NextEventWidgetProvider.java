package com.listify.app.widgets;

import android.content.Context;
import android.widget.RemoteViews;
import com.listify.app.R;
import org.json.JSONObject;

/** Widget "Prossimo evento": conto alla rovescia, titolo, orario e luogo. */
public class NextEventWidgetProvider extends BaseWidgetProvider {

    @Override
    RemoteViews build(Context c, int id, JSONObject snap) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_next);
        long now = System.currentTimeMillis();
        JSONObject next = null;
        for (JSONObject t : WidgetData.items(snap)) {
            if (!"event".equals(t.optString("kind")) || t.optBoolean("done") || !WidgetData.hasTime(t)) continue;
            if (WidgetData.end(t) <= now) continue;
            if (next == null || WidgetData.start(t) < WidgetData.start(next)) next = t;
        }
        if (snap == null || next == null) {
            rv.setTextViewText(R.id.widget_label, "");
            rv.setTextViewText(R.id.widget_value, "—");
            rv.setTextViewText(R.id.widget_event_title, c.getString(snap == null ? Widgets.noData() : R.string.widget_next_empty));
            rv.setTextViewText(R.id.widget_meta, "");
            rv.setOnClickPendingIntent(R.id.widget_root, Widgets.openApp(c, "/calendario", id * 16));
            return rv;
        }
        long s = WidgetData.start(next), e = WidgetData.end(next);
        String today = WidgetData.todayKey(), date = next.optString("date");
        String label, value;
        if (s <= now) {
            label = "in corso fino alle";
            value = WidgetData.hhmm(e);
        } else if (s - now < 60 * 60000L) {
            label = "tra";
            value = Math.max(1, (int) Math.ceil((s - now) / 60000.0)) + " min";
        } else if (date.equals(today)) {
            label = "oggi alle";
            value = WidgetData.hhmm(s);
        } else if (date.equals(WidgetData.addDays(today, 1))) {
            label = "domani alle";
            value = WidgetData.hhmm(s);
        } else {
            label = WidgetData.shortDay(date) + " alle";
            value = WidgetData.hhmm(s);
        }
        String location = next.optString("location", "");
        rv.setTextViewText(R.id.widget_label, label);
        rv.setTextViewText(R.id.widget_value, value);
        rv.setTextViewText(R.id.widget_event_title, next.optString("title"));
        rv.setTextViewText(R.id.widget_meta, WidgetData.hhmm(s) + (location.isEmpty() ? "" : " · " + location));
        rv.setOnClickPendingIntent(R.id.widget_root, Widgets.openApp(c, "task:" + next.optString("id"), id * 16));
        return rv;
    }
}
