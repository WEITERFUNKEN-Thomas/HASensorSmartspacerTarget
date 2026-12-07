package com.noirdraco.hasensorsmartspacertarget

import android.content.Context
import com.kieronquinn.app.smartspacer.sdk.receivers.SmartspacerComplicationUpdateReceiver

/**
 * Smartspacer fragt Complications in ihrem eigenen Takt an ([HomeAssistantComplication] meldet
 * `refreshPeriodMinutes = 15`) — zusätzlich zum Target-Broadcast. Hier wird daraus ein Abruf in
 * den Cache, damit eine offene Complication nicht auf dem Stand von gestern bleibt.
 */
class HomeAssistantComplicationUpdateReceiver : SmartspacerComplicationUpdateReceiver() {

    override fun onRequestSmartspaceComplicationUpdate(
        context: Context,
        requestComplications: List<RequestComplication>
    ) {
        val authority = "${context.packageName}.complication.homeassistant"
        requestComplications
            .filter { it.authority == authority }
            .map { it.smartspacerId }
            .forEach {
                HomeAssistantPrefs.enqueueRefresh(context, it, RefreshLog.TRIGGER_COMPLICATION)
            }
    }
}
