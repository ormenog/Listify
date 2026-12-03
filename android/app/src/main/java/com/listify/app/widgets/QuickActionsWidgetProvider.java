package com.listify.app.widgets;

import android.content.Context;
import android.widget.RemoteViews;
import com.listify.app.R;
import org.json.JSONObject;

/** Widget "Azioni rapide": nuova attività, nuovo evento, nuova lista, cerca. */
public class QuickActionsWidgetProvider extends BaseWidgetProvider {

    @Override
    RemoteViews build(Context c, int id, JSONObject snap) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_quick);
        rv.setOnClickPendingIntent(R.id.quick_task, Widgets.openApp(c, "new-task", id * 16));
        rv.setOnClickPendingIntent(R.id.quick_event, Widgets.openApp(c, "new-event", id * 16 + 1));
        rv.setOnClickPendingIntent(R.id.quick_list, Widgets.openApp(c, "new-list", id * 16 + 2));
        rv.setOnClickPendingIntent(R.id.quick_search, Widgets.openApp(c, "search", id * 16 + 3));
        return rv;
    }
}
