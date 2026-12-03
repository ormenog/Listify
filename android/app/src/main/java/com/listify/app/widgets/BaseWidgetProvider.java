package com.listify.app.widgets;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;
import android.widget.RemoteViews;
import org.json.JSONObject;

/** Base dei widget di Listify: ogni widget costruisce le sue viste dal riepilogo salvato. */
public abstract class BaseWidgetProvider extends AppWidgetProvider {

    abstract RemoteViews build(Context context, int widgetId, JSONObject snapshot);

    /** Widget con un elenco (ListView) da ricaricare insieme alla vista. */
    int collectionViewId() {
        return 0;
    }

    void render(Context context, AppWidgetManager mgr, int[] ids) {
        JSONObject snap = WidgetStore.snapshot(context);
        for (int id : ids) {
            try {
                mgr.updateAppWidget(id, build(context, id, snap));
                if (collectionViewId() != 0) mgr.notifyAppWidgetViewDataChanged(id, collectionViewId());
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] ids) {
        render(context, mgr, ids);
        Widgets.scheduleNext(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager mgr, int id, Bundle options) {
        render(context, mgr, new int[] { id });
    }

    @Override
    public void onDeleted(Context context, int[] ids) {
        for (int id : ids) WidgetStore.removeConfig(context, id);
    }
}
