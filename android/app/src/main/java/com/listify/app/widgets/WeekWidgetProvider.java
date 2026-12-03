package com.listify.app.widgets;

import android.content.Context;
import android.view.View;
import android.widget.RemoteViews;
import com.listify.app.R;
import org.json.JSONObject;

/** Widget "Settimana": i sette giorni da lunedì, oggi evidenziato, puntini per gli impegni. */
public class WeekWidgetProvider extends BaseWidgetProvider {

    private static final String[] LETTERS = { "L", "M", "M", "G", "V", "S", "D" };
    private static final int[] DAY = { R.id.week_d0, R.id.week_d1, R.id.week_d2, R.id.week_d3, R.id.week_d4, R.id.week_d5, R.id.week_d6 };
    private static final int[] LETTER = { R.id.week_l0, R.id.week_l1, R.id.week_l2, R.id.week_l3, R.id.week_l4, R.id.week_l5, R.id.week_l6 };
    private static final int[] NUMBER = { R.id.week_n0, R.id.week_n1, R.id.week_n2, R.id.week_n3, R.id.week_n4, R.id.week_n5, R.id.week_n6 };
    private static final int[] TODAY = { R.id.week_t0, R.id.week_t1, R.id.week_t2, R.id.week_t3, R.id.week_t4, R.id.week_t5, R.id.week_t6 };
    private static final int[] DOTS = { R.id.week_k0, R.id.week_k1, R.id.week_k2, R.id.week_k3, R.id.week_k4, R.id.week_k5, R.id.week_k6 };

    @Override
    RemoteViews build(Context c, int id, JSONObject snap) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_week);
        String today = WidgetData.todayKey();
        String monday = WidgetData.mondayOf(today);
        for (int i = 0; i < 7; i++) {
            String key = WidgetData.addDays(monday, i);
            String day = String.valueOf(Integer.parseInt(key.substring(8)));
            int count = 0;
            for (JSONObject t : WidgetData.items(snap)) if (key.equals(t.optString("date")) && !t.optBoolean("done")) count++;
            boolean isToday = key.equals(today);
            rv.setTextViewText(LETTER[i], LETTERS[i]);
            rv.setTextViewText(NUMBER[i], day);
            rv.setTextViewText(TODAY[i], day);
            rv.setViewVisibility(NUMBER[i], isToday ? View.GONE : View.VISIBLE);
            rv.setViewVisibility(TODAY[i], isToday ? View.VISIBLE : View.GONE);
            rv.setTextViewText(DOTS[i], count == 0 ? "" : "•••".substring(0, Math.min(count, 3)));
            rv.setOnClickPendingIntent(DAY[i], Widgets.openApp(c, "/calendario?vista=giorno&data=" + key, id * 16 + i));
        }
        return rv;
    }
}
