package com.listify.app.widgets;

import android.content.Intent;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import org.json.JSONArray;

/**
 * Collegamento tra l'app (WebView) e i widget:
 * - updateSnapshot: riepilogo dei dati da mostrare (+ conferma delle spunte già applicate);
 * - getPendingActions: spunte fatte dal widget "Lista";
 * - consumeRoute: destinazione richiesta toccando un widget (evento "route" se l'app è già aperta).
 */
@CapacitorPlugin(name = "ListifyWidgets")
public class ListifyWidgetsPlugin extends Plugin {

    private static ListifyWidgetsPlugin instance;
    private String pendingRoute;

    @Override
    public void load() {
        instance = this;
        if (getActivity() != null) takeRoute(getActivity().getIntent());
    }

    @Override
    protected void handleOnNewIntent(Intent intent) {
        super.handleOnNewIntent(intent);
        if (takeRoute(intent)) notifyListeners("route", new JSObject());
    }

    @Override
    protected void handleOnDestroy() {
        if (instance == this) instance = null;
        super.handleOnDestroy();
    }

    private boolean takeRoute(Intent intent) {
        if (intent == null) return false;
        String route = intent.getStringExtra(Widgets.EXTRA_ROUTE);
        if (route == null) return false;
        intent.removeExtra(Widgets.EXTRA_ROUTE); // non riaprire la stessa destinazione (es. dopo una rotazione)
        pendingRoute = route;
        return true;
    }

    @PluginMethod
    public void consumeRoute(PluginCall call) {
        JSObject result = new JSObject();
        result.put("route", pendingRoute);
        pendingRoute = null;
        call.resolve(result);
    }

    @PluginMethod
    public void updateSnapshot(PluginCall call) {
        String snapshot = call.getString("snapshot");
        if (snapshot == null) {
            call.reject("Riepilogo mancante");
            return;
        }
        JSArray ack = call.getArray("ack", new JSArray());
        WidgetStore.saveSnapshot(getContext(), snapshot, ack);
        Widgets.refreshAll(getContext());
        call.resolve();
    }

    @PluginMethod
    public void getPendingActions(PluginCall call) {
        JSONArray pending = WidgetStore.pending(getContext());
        JSObject result = new JSObject();
        try {
            result.put("actions", new JSArray(pending.toString()));
        } catch (Exception e) {
            result.put("actions", new JSArray());
        }
        call.resolve(result);
    }

    /** Chiamato dal widget "Lista" dopo una spunta: se l'app è aperta la applica subito. */
    static void notifyPending() {
        ListifyWidgetsPlugin p = instance;
        if (p != null) p.notifyListeners("pending", new JSObject());
    }
}
