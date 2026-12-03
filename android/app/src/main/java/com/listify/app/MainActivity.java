package com.listify.app;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    @Override
    public void onCreate(Bundle savedInstanceState) {
        // Plugin locale di Listify: sincronizzazione con il calendario del telefono
        registerPlugin(ListifyCalendarPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
