package com.listify.app.widgets;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import com.listify.app.R;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Righe del widget "Lista". */
public class ListWidgetService extends RemoteViewsService {

    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext(), intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0));
    }

    static class Factory implements RemoteViewsFactory {

        private final Context context;
        private final int widgetId;
        private String listId;
        private List<JSONObject> rows = new ArrayList<>();

        Factory(Context context, int widgetId) {
            this.context = context;
            this.widgetId = widgetId;
        }

        @Override
        public void onCreate() {}

        @Override
        public void onDataSetChanged() {
            rows = new ArrayList<>();
            listId = WidgetStore.getConfig(context, widgetId);
            JSONObject list = WidgetData.find(WidgetStore.snapshot(context), "lists", listId);
            JSONArray items = list == null ? null : list.optJSONArray("items");
            if (items == null) return;
            // Da fare prima, poi completati
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.optJSONObject(i);
                    if (item != null && item.optBoolean("done") == (pass == 1)) rows.add(item);
                }
            }
        }

        @Override
        public void onDestroy() {
            rows.clear();
        }

        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public RemoteViews getViewAt(int position) {
            RemoteViews r = new RemoteViews(context.getPackageName(), R.layout.widget_list_row);
            if (position >= rows.size()) return r;
            JSONObject item = rows.get(position);
            boolean done = item.optBoolean("done");
            r.setImageViewResource(R.id.row_check, done ? R.drawable.widget_check_on : R.drawable.widget_check_off);
            r.setTextViewText(R.id.row_name, item.optString("name"));
            r.setTextViewText(R.id.row_name_done, item.optString("name"));
            r.setViewVisibility(R.id.row_name, done ? View.GONE : View.VISIBLE);
            r.setViewVisibility(R.id.row_name_done, done ? View.VISIBLE : View.GONE);
            Intent fill = new Intent();
            fill.putExtra(ListWidgetProvider.EXTRA_LIST, listId);
            fill.putExtra(ListWidgetProvider.EXTRA_ITEM, item.optString("id"));
            fill.putExtra(ListWidgetProvider.EXTRA_DONE, !done);
            r.setOnClickFillInIntent(R.id.row_root, fill);
            return r;
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 1;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public boolean hasStableIds() {
            return false;
        }
    }
}
