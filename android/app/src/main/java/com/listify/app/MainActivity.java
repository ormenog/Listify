package com.listify.app;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;
import com.listify.app.widgets.ListifyWidgetsPlugin;

public class MainActivity extends BridgeActivity {

    @Override
    public void onCreate(Bundle savedInstanceState) {
        // Plugin locale di Listify: sincronizzazione con il calendario del telefono
        registerPlugin(ListifyCalendarPlugin.class);
        // Widget della schermata Home
        registerPlugin(ListifyWidgetsPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
