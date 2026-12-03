package com.listify.app.widgets;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import com.listify.app.R;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;

/** Righe del widget "Oggi". */
public class TodayWidgetService extends RemoteViewsService {

    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext());
    }

    static class Factory implements RemoteViewsFactory {

        private final Context context;
        private List<JSONObject> rows = new ArrayList<>();

        Factory(Context context) {
            this.context = context;
        }

        @Override
        public void onCreate() {}

        @Override
        public void onDataSetChanged() {
            rows = TodayWidgetProvider.remaining(WidgetStore.snapshot(context), WidgetData.todayKey(), System.currentTimeMillis());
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
            RemoteViews r = new RemoteViews(context.getPackageName(), R.layout.widget_today_row);
            if (position >= rows.size()) return r;
            JSONObject t = rows.get(position);
            r.setTextViewText(R.id.row_time, WidgetData.hasTime(t) ? t.optString("time") : "—");
            r.setInt(R.id.row_bar, "setBackgroundResource", WidgetData.toneBar(t.optString("tone")));
            r.setTextViewText(R.id.row_title, t.optString("title"));
            r.setOnClickFillInIntent(R.id.row_root, Widgets.routeFillIn("task:" + t.optString("id")));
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
