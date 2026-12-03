package com.listify.app.widgets;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;
import com.listify.app.R;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

/** Widget "Oggi": impegni di oggi ancora da fare, in ordine di orario. */
public class TodayWidgetProvider extends BaseWidgetProvider {

    @Override
    int collectionViewId() {
        return R.id.widget_list;
    }

    @Override
    RemoteViews build(Context c, int id, JSONObject snap) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_today);
        String today = WidgetData.todayKey();
        long now = System.currentTimeMillis();
        int passed = snap == null ? 0 : countPassed(snap, today, now);
        String sub = WidgetData.shortDay(today) + (passed > 0 ? " · " + passed + (passed == 1 ? " passato" : " passati") : "");
        rv.setTextViewText(R.id.widget_subtitle, sub);
        rv.setOnClickPendingIntent(R.id.widget_header, Widgets.openApp(c, "/agenda", id * 16));
        rv.setOnClickPendingIntent(R.id.widget_plus, Widgets.openApp(c, "new-task", id * 16 + 1));

        Intent svc = new Intent(c, TodayWidgetService.class);
        svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        svc.setData(Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));
        rv.setRemoteAdapter(R.id.widget_list, svc);
        rv.setEmptyView(R.id.widget_list, R.id.widget_empty);
        rv.setTextViewText(R.id.widget_empty, c.getString(snap == null ? Widgets.noData() : R.string.widget_today_empty));
        rv.setPendingIntentTemplate(R.id.widget_list, Widgets.openAppTemplate(c, id * 16 + 2));
        return rv;
    }

    private static boolean isToday(JSONObject t, String today) {
        return today.equals(t.optString("date"));
    }

    private static boolean passed(JSONObject t, long now) {
        return t.optBoolean("done") || (WidgetData.hasTime(t) && WidgetData.end(t) <= now);
    }

    static List<JSONObject> remaining(JSONObject snap, String today, long now) {
        List<JSONObject> timed = new ArrayList<>(), untimed = new ArrayList<>();
        for (JSONObject t : WidgetData.items(snap)) {
            if (!isToday(t, today) || passed(t, now)) continue;
            (WidgetData.hasTime(t) ? timed : untimed).add(t);
        }
        timed.addAll(untimed);
        return timed;
    }

    static int countPassed(JSONObject snap, String today, long now) {
        int n = 0;
        for (JSONObject t : WidgetData.items(snap)) if (isToday(t, today) && passed(t, now)) n++;
        return n;
    }
}
