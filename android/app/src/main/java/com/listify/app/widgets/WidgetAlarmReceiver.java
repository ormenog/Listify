package com.listify.app.widgets;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Aggiornamento a tempo dei widget (nuovo giorno, prossimo evento). */
public class WidgetAlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        Widgets.refreshAll(context);
    }
}
