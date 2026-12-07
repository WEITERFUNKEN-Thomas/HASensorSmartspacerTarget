package com.noirdraco.hasensorsmartspacertarget

import android.content.Context
import androidx.work.WorkerParameters
import com.kieronquinn.app.smartspacer.sdk.provider.SmartspacerComplicationProvider
import com.kieronquinn.app.smartspacer.sdk.provider.SmartspacerTargetProvider

/**
 * Abruf fürs Sensor-Target und für die Sensor-Complication. Benachrichtigt Smartspacer nach
 * **jedem** Lauf, auch bei Fehlern — so erscheint der erste Wert bzw. verschwindet der
 * „Lädt …“-Platzhalter zuverlässig, in beiden Anzeigen.
 */
class HomeAssistantWorker(
    appContext: Context,
    params: WorkerParameters
) : HaRefreshWorker(appContext, params) {

    override val kind = "target"

    override fun onFinished(smartspacerId: String) {
        SmartspacerTargetProvider.notifyChange(
            applicationContext, HomeAssistantTarget::class.java, smartspacerId
        )
        // Dieselbe smartspacerId kann zusätzlich als Complication eingerichtet sein; die IDs sind
        // je Provider getrennt, deshalb beide benachrichtigen (der Aufruf ist ein No-Op, wenn die
        // Complication nicht existiert).
        SmartspacerComplicationProvider.notifyChange(
            applicationContext, HomeAssistantComplication::class.java, smartspacerId
        )
    }
}
