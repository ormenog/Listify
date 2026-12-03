package com.listify.app.widgets;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import com.listify.app.MainActivity;
import com.listify.app.R;
import java.util.Calendar;
import org.json.JSONObject;

/** Funzioni comuni: aggiornamento di tutti i widget, apertura dell'app e prossimo aggiornamento a tempo. */
public final class Widgets {

    public static final String EXTRA_ROUTE = "listify_route";

    private Widgets() {}

    static final Class<?>[] PROVIDERS = {
        TodayWidgetProvider.class,
        NextEventWidgetProvider.class,
        QuickActionsWidgetProvider.class,
        ProjectWidgetProvider.class,
        WeekWidgetProvider.class,
        ListWidgetProvider.class,
    };

    /** Ridisegna tutti i widget presenti sulla Home e programma il prossimo aggiornamento. */
    public static void refreshAll(Context c) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(c);
        for (Class<?> cls : PROVIDERS) {
            int[] ids = mgr.getAppWidgetIds(new ComponentName(c, cls));
            if (ids == null || ids.length == 0) continue;
            try {
                BaseWidgetProvider provider = (BaseWidgetProvider) cls.getDeclaredConstructor().newInstance();
                provider.render(c, mgr, ids);
            } catch (Exception ignored) {}
        }
        scheduleNext(c);
    }

    /** Apre Listify su una destinazione: una rotta ('/liste/…') o un'azione ('new-task', 'task:<id>', …). */
    static PendingIntent openApp(Context c, String route, int requestCode) {
        Intent i = baseIntent(c);
        i.putExtra(EXTRA_ROUTE, route);
        // Un URI diverso per ogni destinazione: Android non confonde i PendingIntent tra loro
        i.setData(Uri.parse("listify://widget/" + requestCode + "/" + Uri.encode(route)));
        return PendingIntent.getActivity(c, requestCode, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Modello per le righe delle liste nei widget: ogni riga aggiunge la propria destinazione. */
    static PendingIntent openAppTemplate(Context c, int requestCode) {
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) flags |= PendingIntent.FLAG_MUTABLE;
        return PendingIntent.getActivity(c, requestCode, baseIntent(c), flags);
    }

    static Intent routeFillIn(String route) {
        Intent fill = new Intent();
        fill.putExtra(EXTRA_ROUTE, route);
        fill.setData(Uri.parse("listify://widget/row/" + Uri.encode(route)));
        return fill;
    }

    private static Intent baseIntent(Context c) {
        Intent i = new Intent(c, MainActivity.class);
        i.setAction(Intent.ACTION_VIEW);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return i;
    }

    /**
     * Prossimo aggiornamento a tempo (inesatto, senza permessi speciali): a mezzanotte, all'inizio e alla
     * fine degli impegni di oggi e, con un evento entro un'ora, ogni 5 minuti per il conto alla rovescia.
     */
    static void scheduleNext(Context c) {
        long now = System.currentTimeMillis();
        Calendar midnight = Calendar.getInstance();
        midnight.add(Calendar.DAY_OF_MONTH, 1);
        midnight.set(Calendar.HOUR_OF_DAY, 0);
        midnight.set(Calendar.MINUTE, 0);
        midnight.set(Calendar.SECOND, 30);
        long next = midnight.getTimeInMillis();
        JSONObject snap = WidgetStore.snapshot(c);
        for (JSONObject t : WidgetData.items(snap)) {
            if (!WidgetData.hasTime(t)) continue;
            long s = WidgetData.start(t), e = WidgetData.end(t);
            if (s > now && s < next) next = s;
            if (e > now && e < next) next = e;
            if (s > now && s - now <= 60 * 60000L) next = Math.min(next, now + 5 * 60000L);
        }
        next = Math.max(next, now + 60000L);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(c, WidgetAlarmReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 9001, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.set(AlarmManager.RTC, next, pi);
    }

    static String text(Context c, int res) {
        return c.getString(res);
    }

    static int noData() {
        return R.string.widget_no_data;
    }
}
