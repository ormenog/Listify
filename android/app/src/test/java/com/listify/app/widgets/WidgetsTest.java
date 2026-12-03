package com.listify.app.widgets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ListView;
import android.widget.RemoteViews;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import com.listify.app.R;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Calendar;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAppWidgetManager;

/**
 * Widget disegnati con il vero codice nativo in un Android simulato (Robolectric).
 * I dati sono nel formato di src/lib/widgetSnapshot.js, con orari relativi al momento del test.
 * Con -DwidgetSnapshot=<file> si usa invece un riepilogo generato dall'app.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class WidgetsTest {

    private Context context;
    private ShadowAppWidgetManager widgets;
    private String today;

    @Before
    public void setUp() throws Exception {
        context = ApplicationProvider.getApplicationContext();
        widgets = Shadows.shadowOf(AppWidgetManager.getInstance(context));
        today = WidgetData.todayKey();
        String external = System.getProperty("widgetSnapshot");
        String json = external != null && !external.isEmpty()
            ? new String(Files.readAllBytes(Paths.get(external)), StandardCharsets.UTF_8)
            : snapshot().toString();
        WidgetStore.saveSnapshot(context, json, new JSONArray());
    }

    // ---- Dati di prova -------------------------------------------------------------------

    private static String hm(Calendar c) {
        return String.format(java.util.Locale.ROOT, "%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    /** Orario tra `minutes` minuti, o null se cade in un altro giorno. */
    private String at(int minutes) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.MINUTE, minutes);
        return WidgetData.key(c).equals(today) ? hm(c) : null;
    }

    private JSONObject item(String id, String kind, String title, String date, String time, String location, boolean done, String tone) throws Exception {
        return new JSONObject().put("id", id).put("kind", kind).put("title", title).put("date", date).put("time", time == null ? JSONObject.NULL : time)
            .put("endTime", JSONObject.NULL).put("location", location).put("done", done).put("tone", tone);
    }

    private JSONObject snapshot() throws Exception {
        JSONArray items = new JSONArray()
            .put(item("e_past", "event", "Evento passato", today, at(-120), "", false, "sage"))
            .put(item("e_soon", "event", "Partenza dall'hotel", today, at(30), "Stazione FGC Gràcia", false, "sage"))
            .put(item("e_later", "event", "Terrazza 360°", today, at(180), "Rambla del Raval, 17", false, "lavender"))
            .put(item("t_untimed", "task", "Comprare la T-casual", today, null, "", false, "sage"))
            .put(item("t_done", "task", "Attività fatta", today, null, "", true, "lavender"))
            .put(item("e_tomorrow", "event", "Park Güell", WidgetData.addDays(today, 1), "09:30", "Park Güell", false, "sage"));
        JSONArray listItems = new JSONArray()
            .put(new JSONObject().put("id", "i1").put("name", "Documenti").put("done", false))
            .put(new JSONObject().put("id", "i3").put("name", "Powerbank").put("done", false))
            .put(new JSONObject().put("id", "i2").put("name", "Caricatore cell").put("done", true));
        JSONArray lists = new JSONArray().put(new JSONObject().put("id", "l1").put("name", "Cose da portare a Barcellona").put("tone", "lavender")
            .put("projectId", "p1").put("done", 1).put("total", 3).put("items", listItems));
        JSONArray projects = new JSONArray()
            .put(new JSONObject().put("id", "p1").put("name", "Barcellona 11–15 dicembre").put("tone", "amber").put("status", "planned")
                .put("startDate", WidgetData.addDays(today, 8)).put("endDate", WidgetData.addDays(today, 12)).put("done", 1).put("total", 4))
            .put(new JSONObject().put("id", "p2").put("name", "In corso").put("tone", "sage").put("status", "active")
                .put("startDate", WidgetData.addDays(today, -2)).put("endDate", WidgetData.addDays(today, 2)).put("done", 0).put("total", 0));
        return new JSONObject().put("version", 1).put("items", items).put("projects", projects).put("lists", lists);
    }

    // ---- Utilità -------------------------------------------------------------------------

    private View view(int widgetId) {
        View v = widgets.getViewFor(widgetId);
        assertNotNull("widget non disegnato", v);
        return v;
    }

    private String text(View root, int id) {
        TextView t = root.findViewById(id);
        assertNotNull("vista mancante " + id, t);
        return t.getText().toString();
    }

    private View row(RemoteViews rv) {
        return rv.apply(context, new FrameLayout(context));
    }

    // ---- Test ----------------------------------------------------------------------------

    @Test
    public void oggi_mostraSoloImpegniDaFare_inOrdine() {
        int id = widgets.createWidget(TodayWidgetProvider.class, R.layout.widget_today);
        String sub = text(view(id), R.id.widget_subtitle);
        assertTrue(sub, sub.startsWith(WidgetData.shortDay(today)));

        TodayWidgetService.Factory f = new TodayWidgetService.Factory(context);
        f.onDataSetChanged();
        StringBuilder titles = new StringBuilder();
        for (int i = 0; i < f.getCount(); i++) titles.append(text(row(f.getViewAt(i)), R.id.row_title)).append(" | ");
        String all = titles.toString();
        assertFalse(all, all.contains("Evento passato"));
        assertFalse(all, all.contains("Attività fatta"));
        assertFalse(all, all.contains("Park Güell")); // domani
        assertTrue(all, all.contains("Comprare la T-casual"));
        // Attività senza orario in fondo, con il trattino al posto dell'ora
        View last = row(f.getViewAt(f.getCount() - 1));
        assertEquals("Comprare la T-casual", text(last, R.id.row_title));
        assertEquals("—", text(last, R.id.row_time));
        System.out.println("Oggi: " + sub + " → " + all);
    }

    @Test
    public void prossimoEvento_contoAllaRovescia() {
        int id = widgets.createWidget(NextEventWidgetProvider.class, R.layout.widget_next);
        View v = view(id);
        String label = text(v, R.id.widget_label), value = text(v, R.id.widget_value), title = text(v, R.id.widget_event_title);
        System.out.println("Prossimo: " + label + " / " + value + " / " + title + " / " + text(v, R.id.widget_meta));
        assertEquals("Prossimo", text(v, R.id.widget_title)); // intestazione intatta
        if (at(30) != null) {
            assertEquals("tra", label);
            assertTrue(value, value.endsWith(" min"));
            assertEquals("Partenza dall'hotel", title);
            assertTrue(text(v, R.id.widget_meta).endsWith("Stazione FGC Gràcia"));
        } else {
            assertEquals("Park Güell", title);
        }
    }

    @Test
    public void azioniRapide_quattroPulsanti() {
        int id = widgets.createWidget(QuickActionsWidgetProvider.class, R.layout.widget_quick);
        View v = view(id);
        for (int b : new int[] { R.id.quick_task, R.id.quick_event, R.id.quick_list, R.id.quick_search }) {
            assertTrue(v.findViewById(b).hasOnClickListeners());
        }
    }

    @Test
    public void progetto_contoAllaRovesciaEGiornoCorrente() {
        int id = widgets.createWidget(ProjectWidgetProvider.class, R.layout.widget_project);
        assertEquals(context.getString(R.string.widget_project_missing), text(view(id), R.id.widget_name));

        WidgetStore.setConfig(context, id, "p1");
        Widgets.refreshAll(context);
        View v = view(id);
        System.out.println("Progetto p1: " + text(v, R.id.widget_name) + " / " + text(v, R.id.widget_label) + " " + text(v, R.id.widget_value) + " / " + text(v, R.id.widget_meta));
        assertEquals("Barcellona 11–15 dicembre", text(v, R.id.widget_name));
        assertEquals("inizia", text(v, R.id.widget_label));
        assertEquals("tra 8 giorni", text(v, R.id.widget_value));
        assertEquals("1 di 4 · 25%", text(v, R.id.widget_meta));

        WidgetStore.setConfig(context, id, "p2");
        Widgets.refreshAll(context);
        v = view(id);
        assertEquals("Giorno 3", text(v, R.id.widget_value));
        assertEquals("di 5", text(v, R.id.widget_label));
    }

    @Test
    public void settimana_oggiEvidenziatoEPuntini() {
        int id = widgets.createWidget(WeekWidgetProvider.class, R.layout.widget_week);
        View v = view(id);
        String monday = WidgetData.mondayOf(today);
        int todayIndex = WidgetData.diffDays(monday, today);
        int[] todayIds = { R.id.week_t0, R.id.week_t1, R.id.week_t2, R.id.week_t3, R.id.week_t4, R.id.week_t5, R.id.week_t6 };
        int[] dots = { R.id.week_k0, R.id.week_k1, R.id.week_k2, R.id.week_k3, R.id.week_k4, R.id.week_k5, R.id.week_k6 };
        for (int i = 0; i < 7; i++) {
            assertEquals(i == todayIndex ? View.VISIBLE : View.GONE, v.findViewById(todayIds[i]).getVisibility());
        }
        assertEquals(String.valueOf(Integer.parseInt(today.substring(8))), text(v, todayIds[todayIndex]));
        // Oggi: almeno 3 impegni non completati → tre puntini
        assertEquals("•••", text(v, dots[todayIndex]));
        assertEquals("L", text(v, R.id.week_l0));
    }

    @Test
    public void lista_spuntaDalWidget_restaInCodaFinoAllaConferma() throws Exception {
        int id = widgets.createWidget(ListWidgetProvider.class, R.layout.widget_list);
        WidgetStore.setConfig(context, id, "l1");
        Widgets.refreshAll(context);
        assertEquals("Cose da portare a Barcellona", text(view(id), R.id.widget_name));
        assertEquals("1/3", text(view(id), R.id.widget_count));

        ListWidgetService.Factory f = new ListWidgetService.Factory(context, id);
        f.onDataSetChanged();
        assertEquals(3, f.getCount());
        assertEquals("Documenti", text(row(f.getViewAt(0)), R.id.row_name));

        // Tocco su "Documenti" (il widget invia questo intent al provider)
        Intent toggle = new Intent(context, ListWidgetProvider.class).setAction(ListWidgetProvider.ACTION_TOGGLE)
            .putExtra(ListWidgetProvider.EXTRA_LIST, "l1").putExtra(ListWidgetProvider.EXTRA_ITEM, "i1").putExtra(ListWidgetProvider.EXTRA_DONE, true);
        new ListWidgetProvider().onReceive(context, toggle);

        JSONArray pending = WidgetStore.pending(context);
        assertEquals(1, pending.length());
        assertEquals("i1", pending.getJSONObject(0).getString("itemId"));
        assertEquals("2/3", text(view(id), R.id.widget_count));
        f.onDataSetChanged();
        // Da fare prima, completati dopo: "Documenti" ora è tra i completati
        assertEquals("Powerbank", text(row(f.getViewAt(0)), R.id.row_name));
        assertEquals(View.VISIBLE, row(f.getViewAt(2)).findViewById(R.id.row_name_done).getVisibility());
        // Anche il progetto collegato alla lista avanza
        assertEquals(2, WidgetData.find(WidgetStore.snapshot(context), "projects", "p1").getInt("done"));

        // Un riepilogo dall'app senza conferma non cancella la spunta
        WidgetStore.saveSnapshot(context, snapshot().toString(), new JSONArray());
        assertEquals("2/3", WidgetData.find(WidgetStore.snapshot(context), "lists", "l1").getInt("done") + "/3");
        // Conferma dell'app: la spunta esce dalla coda
        WidgetStore.saveSnapshot(context, snapshot().toString(), new JSONArray().put(pending.getJSONObject(0).getString("id")));
        assertEquals(0, WidgetStore.pending(context).length());
    }

    @Test
    public void sceltaDellaLista_salvaEChiude() {
        int id = widgets.createWidget(ListWidgetProvider.class, R.layout.widget_list);
        Intent intent = new Intent(context, WidgetConfigureActivity.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        ActivityController<WidgetConfigureActivity> ctl = Robolectric.buildActivity(WidgetConfigureActivity.class, intent).setup();
        Activity a = ctl.get();
        ListView list = findListView(a.getWindow().getDecorView());
        assertNotNull(list);
        assertEquals(1, list.getAdapter().getCount());
        assertEquals("Cose da portare a Barcellona", list.getAdapter().getItem(0));
        list.performItemClick(list, 0, 0);
        assertEquals("l1", WidgetStore.getConfig(context, id));
        assertEquals(Activity.RESULT_OK, Shadows.shadowOf(a).getResultCode());
        assertTrue(a.isFinishing());
    }

    @Test
    public void senzaDati_messaggioPerAprireLapp() {
        context.getSharedPreferences("listify_widgets", Context.MODE_PRIVATE).edit().clear().commit();
        int id = widgets.createWidget(NextEventWidgetProvider.class, R.layout.widget_next);
        assertEquals(context.getString(R.string.widget_no_data), text(view(id), R.id.widget_event_title));
    }

    private static ListView findListView(View v) {
        if (v instanceof ListView) return (ListView) v;
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                ListView found = findListView(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }
}
