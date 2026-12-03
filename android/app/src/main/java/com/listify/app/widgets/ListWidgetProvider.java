package com.listify.app.widgets;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.widget.RemoteViews;
import com.listify.app.R;
import org.json.JSONObject;

/** Widget "Lista": elementi della lista scelta; toccando una riga la si spunta senza aprire l'app. */
public class ListWidgetProvider extends BaseWidgetProvider {

    static final String ACTION_TOGGLE = "com.listify.app.widgets.TOGGLE_ITEM";
    static final String EXTRA_LIST = "listId";
    static final String EXTRA_ITEM = "itemId";
    static final String EXTRA_DONE = "done";

    @Override
    int collectionViewId() {
        return R.id.widget_list;
    }

    @Override
    RemoteViews build(Context c, int id, JSONObject snap) {
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_list);
        String listId = WidgetStore.getConfig(c, id);
        JSONObject list = WidgetData.find(snap, "lists", listId);
        if (list == null) {
            rv.setTextViewText(R.id.widget_name, c.getString(R.string.widget_list_title));
            rv.setTextViewText(R.id.widget_count, "");
            rv.setOnClickPendingIntent(R.id.widget_header, Widgets.openApp(c, "/liste", id * 16));
        } else {
            rv.setTextViewText(R.id.widget_name, list.optString("name"));
            rv.setTextViewText(R.id.widget_count, list.optInt("done") + "/" + list.optInt("total"));
            rv.setOnClickPendingIntent(R.id.widget_header, Widgets.openApp(c, "/liste/" + list.optString("id"), id * 16));
        }
        Intent svc = new Intent(c, ListWidgetService.class);
        svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        svc.setData(Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));
        rv.setRemoteAdapter(R.id.widget_list, svc);
        rv.setEmptyView(R.id.widget_list, R.id.widget_empty);
        int empty = snap == null ? Widgets.noData() : list == null ? R.string.widget_list_missing : R.string.widget_list_empty;
        rv.setTextViewText(R.id.widget_empty, c.getString(empty));

        Intent toggle = new Intent(c, ListWidgetProvider.class).setAction(ACTION_TOGGLE);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= PendingIntent.FLAG_MUTABLE;
        rv.setPendingIntentTemplate(R.id.widget_list, PendingIntent.getBroadcast(c, id * 16 + 1, toggle, flags));
        return rv;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (ACTION_TOGGLE.equals(intent.getAction())) {
            String listId = intent.getStringExtra(EXTRA_LIST), itemId = intent.getStringExtra(EXTRA_ITEM);
            if (listId != null && itemId != null) {
                WidgetStore.addPending(context, listId, itemId, intent.getBooleanExtra(EXTRA_DONE, true));
                Widgets.refreshAll(context);
                ListifyWidgetsPlugin.notifyPending();
            }
            return;
        }
        super.onReceive(context, intent);
    }
}
