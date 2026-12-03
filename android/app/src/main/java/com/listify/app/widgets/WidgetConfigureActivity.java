package com.listify.app.widgets;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProviderInfo;
import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import com.listify.app.R;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Scelta del progetto o della lista quando si aggiunge (o si riconfigura) un widget. */
public class WidgetConfigureActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setResult(RESULT_CANCELED);
        Bundle extras = getIntent().getExtras();
        final int widgetId = extras == null ? AppWidgetManager.INVALID_APPWIDGET_ID : extras.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish();
            return;
        }
        AppWidgetProviderInfo info = AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId);
        boolean project = info != null && info.provider.getClassName().endsWith("ProjectWidgetProvider");

        int pad = dp(20);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, pad, 0, dp(8));
        TextView title = new TextView(this);
        title.setText(project ? R.string.widget_pick_project : R.string.widget_pick_list);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        title.setPadding(pad, 0, pad, dp(10));
        root.addView(title);

        JSONObject snap = WidgetStore.snapshot(this);
        JSONArray source = snap == null ? null : snap.optJSONArray(project ? "projects" : "lists");
        final List<String> ids = new ArrayList<>();
        List<String> names = new ArrayList<>();
        if (source != null) {
            for (int i = 0; i < source.length(); i++) {
                JSONObject o = source.optJSONObject(i);
                if (o == null) continue;
                ids.add(o.optString("id"));
                names.add(o.optString("name"));
            }
        }
        if (ids.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(snap == null ? R.string.widget_no_data : project ? R.string.widget_pick_project_empty : R.string.widget_pick_list_empty);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            empty.setPadding(pad, dp(4), pad, pad);
            root.addView(empty);
        } else {
            ListView listView = new ListView(this);
            listView.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, names));
            listView.setOnItemClickListener((parent, view, position, rowId) -> {
                WidgetStore.setConfig(this, widgetId, ids.get(position));
                Widgets.refreshAll(this);
                setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId));
                finish();
            });
            root.addView(listView, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        setContentView(root);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
