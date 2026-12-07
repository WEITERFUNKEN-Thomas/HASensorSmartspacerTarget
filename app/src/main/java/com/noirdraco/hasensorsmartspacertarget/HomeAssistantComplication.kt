package com.noirdraco.hasensorsmartspacertarget

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.kieronquinn.app.smartspacer.sdk.SmartspacerConstants
import com.kieronquinn.app.smartspacer.sdk.model.CompatibilityState
import com.kieronquinn.app.smartspacer.sdk.model.SmartspaceAction
import com.kieronquinn.app.smartspacer.sdk.model.uitemplatedata.Icon
import com.kieronquinn.app.smartspacer.sdk.model.uitemplatedata.TapAction
import com.kieronquinn.app.smartspacer.sdk.model.uitemplatedata.Text
import com.kieronquinn.app.smartspacer.sdk.provider.SmartspacerComplicationProvider
import com.kieronquinn.app.smartspacer.sdk.utils.ComplicationTemplate
import java.time.LocalDate
import android.graphics.drawable.Icon as AndroidIcon

/**
 * Zeigt denselben Sensorwert wie [HomeAssistantTarget], aber als Complication — also in der
 * schmalen Spalte neben dem Target (z. B. neben dem Gruß), nicht als eigene Zeile.
 *
 * Gelesen wird ausschließlich der vom Worker gefüllte Cache: eine Complication wird bei jeder
 * Smartspace-Auswertung abgefragt, ein Netzwerk-Call hier würde die Anzeige ausbremsen.
 */
class HomeAssistantComplication : SmartspacerComplicationProvider() {

    private companion object {
        // HA-Zustände, die "kein echter Wert" bedeuten
        val UNAVAILABLE_STATES = setOf("unavailable", "unknown", "none", "")

        // Paketnamen der Home-Assistant-App (Vollversion und minimale Variante)
        val HA_PACKAGES = listOf(
            "io.homeassistant.companion.android",
            "io.homeassistant.companion.android.minimal"
        )
    }

    override fun getSmartspaceActions(smartspacerId: String): List<SmartspaceAction> {
        val context = provideContext()
        // Kein Netzwerk-Call hier — es wird nur der vom Worker gecachte Wert gelesen
        val value = HomeAssistantPrefs.loadLastValue(context, smartspacerId)
        val settings = HomeAssistantPrefs.loadSettings(context, smartspacerId)

        // Selbstheilung: fürs Auffrischen per Doze-Heartbeat registrieren (auch für Complications,
        // die vor dieser Änderung eingerichtet wurden). Schreibt nur, wenn die ID noch fehlt.
        if (settings != null) HomeAssistantPrefs.addComplicationId(context, smartspacerId)

        // Anzeige-Filter wie beim Target: passt der Zustand nicht, gibt es keine Complication —
        // eine leere Liste blendet sie im Smartspace komplett aus. Solange noch kein Wert im Cache
        // liegt, wird ebenfalls nichts angezeigt (der Nutzer will den Platzhalter ja gerade nicht).
        // Liefert der Sensor Termine (Waste Collection Schedule), wird jeder Termin einzeln geprüft.
        var appointmentTexts: List<String>? = null
        if (settings != null && ShowRule.isSet(settings.showOnlyIf)) {
            if (value == null) return emptyList()
            if (value.appointments.isNotEmpty()) {
                appointmentTexts = Appointments.texts(
                    value.appointments, LocalDate.now(), settings.showOnlyIf
                ) { days -> dayText(context, days) }
                if (appointmentTexts.isEmpty()) return emptyList()
            } else if (!ShowRule.matches(value.state, settings.showOnlyIf)) {
                return emptyList()
            }
        }

        val content = appointmentTexts?.joinToString(" · ")
            ?: when {
                value == null -> context.getString(R.string.target_loading)
                isUnavailable(value.state) -> context.getString(R.string.target_unavailable)
                else -> ComplicationText.format(value.state, value.unit)
            }
        // Sensor-eigenes Symbol aus HA (mdi:... bzw. device_class), sonst Haus-Fallback
        val iconRes = value?.let { HaIcons.resolve(it.icon, it.deviceClass).drawableRes }
            ?: R.drawable.ic_home_assistant

        val complication = ComplicationTemplate.Basic(
            id = "ha_c_$smartspacerId",
            icon = Icon(AndroidIcon.createWithResource(context, iconRes)),
            content = Text(content),
            onClick = TapAction(intent = onClickIntent(context, smartspacerId, settings))
        ).create()
        return listOf(complication)
    }

    override fun getConfig(smartspacerId: String?): Config {
        val context = provideContext()
        return Config(
            label = context.getString(R.string.complication_label),
            description = context.getString(R.string.complication_description),
            icon = AndroidIcon.createWithResource(context, R.drawable.ic_home_assistant),
            allowAddingMoreThanOnce = true,
            configActivity = setupIntent(context),
            setupActivity = setupIntent(context),
            refreshPeriodMinutes = 15,
            compatibilityState = CompatibilityState.Compatible
        )
    }

    override fun onProviderRemoved(smartspacerId: String) {
        val context = provideContext()
        HomeAssistantPrefs.cancelRefresh(context, smartspacerId)
        HomeAssistantPrefs.removeComplicationId(context, smartspacerId)
        // Hängt nichts mehr am Heartbeat (kein Target, keine Complication, keine Bedingung), den
        // Alarm einstellen.
        if (HomeAssistantPrefs.hasNothingToRefresh(context)) {
            HomeAssistantPrefs.cancelHeartbeat(context)
        }
        HomeAssistantPrefs.clear(context, smartspacerId)
    }

    /**
     * Tap öffnet den Verlauf dieses Sensors in Home Assistant. Ist die HA-App installiert, wird sie
     * per Deep-Link (homeassistant://) und explizit gesetztem Paket geöffnet — so fängt der Browser
     * den Link nicht ab und die angemeldete Sitzung der App wird genutzt. Nur ohne HA-App als
     * Fallback die Web-Oberfläche; ohne Einstellungen (noch nicht eingerichtet) das Setup.
     */
    private fun onClickIntent(
        context: Context,
        smartspacerId: String,
        settings: SensorSettings?
    ): Intent {
        if (settings == null) {
            return Intent(context, SetupActivity::class.java)
                .putExtra(SmartspacerConstants.EXTRA_SMARTSPACER_ID, smartspacerId)
                .putExtra(SetupActivity.EXTRA_MODE, SetupActivity.MODE_COMPLICATION)
        }
        val entityQuery = "history?entity_id=" + Uri.encode(settings.entityId)
        val haPackage = installedHaPackage(context)
        return if (haPackage != null) {
            Intent(Intent.ACTION_VIEW, Uri.parse("homeassistant://navigate/$entityQuery"))
                .setPackage(haPackage)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse(settings.baseUrl.trimEnd('/') + "/" + entityQuery)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun setupIntent(context: Context) = Intent(context, SetupActivity::class.java)
        .putExtra(SetupActivity.EXTRA_MODE, SetupActivity.MODE_COMPLICATION)

    // Abstand eines Termins in Tagen → „Heute“ / „Morgen“ / „in 3 Tagen“
    private fun dayText(context: Context, days: Long): String = when (days) {
        0L -> context.getString(R.string.appointment_today)
        1L -> context.getString(R.string.appointment_tomorrow)
        else -> context.resources.getQuantityString(
            R.plurals.appointment_in_days, days.toInt(), days.toInt()
        )
    }

    private fun isUnavailable(state: String): Boolean =
        state.trim().lowercase() in UNAVAILABLE_STATES

    private fun installedHaPackage(context: Context): String? = HA_PACKAGES.firstOrNull {
        try {
            context.packageManager.getPackageInfo(it, 0)
            true
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }
}
