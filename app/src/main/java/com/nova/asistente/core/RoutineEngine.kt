package com.nova.asistente.core

import android.content.Context
import com.nova.asistente.data.RoutineItem
import com.nova.asistente.data.VexiaPrefs
import org.json.JSONArray
import org.json.JSONObject

/**
 * Motor real de rutinas automáticas de Vexia (persistentes en JSON local).
 * Cada rutina ejecuta acciones reales de Android: volumen, linterna, limpieza,
 * apertura de apps, briefing diario y respuesta por voz.
 */
object RoutineEngine {
    private const val KEY = "routines_json"

    fun defaults(): List<RoutineItem> = listOf(
        RoutineItem(
            id = "work_mode",
            name = "Modo Trabajo",
            triggerPhrase = "modo trabajo",
            summary = "Volumen 40% · Briefing diario · Abre Calendario",
            volumePct = 40,
            torchOn = false,
            runBriefing = true,
            speakLine = "Modo trabajo activado. Preparo tu resumen y optimizo tu enfoque.",
            enabled = true
        ),
        RoutineItem(
            id = "night_mode",
            name = "Modo Noche",
            triggerPhrase = "modo noche",
            summary = "Volumen 10% · Limpieza de caché · Apaga linterna",
            volumePct = 10,
            torchOn = false,
            runCleaner = true,
            speakLine = "Modo noche activado. Bajé el volumen, apagué la linterna y limpié archivos temporales.",
            enabled = true
        ),
        RoutineItem(
            id = "focus_mode",
            name = "Modo Enfoque",
            triggerPhrase = "modo enfoque",
            summary = "Silencia volumen · Optimiza dispositivo",
            volumePct = 0,
            torchOn = false,
            runCleaner = true,
            speakLine = "Modo enfoque listo. Silencié el audio multimedia para que te concentres.",
            enabled = true
        )
    )

    fun load(ctx: Context): List<RoutineItem> {
        val raw = VexiaPrefs.get(ctx, KEY, "")
        if (raw.isBlank()) return defaults().also { save(ctx, it) }
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() == 0) return defaults()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val torchStr = o.optString("torch", "none")
                    add(
                        RoutineItem(
                            id = o.optString("id", "r_$i"),
                            name = o.optString("name", "Rutina"),
                            triggerPhrase = o.optString("trigger", ""),
                            summary = o.optString("summary", ""),
                            volumePct = o.optInt("vol", -1),
                            torchOn = when (torchStr) {
                                "on" -> true
                                "off" -> false
                                else -> null
                            },
                            openApp = o.optString("openApp", ""),
                            runCleaner = o.optBoolean("clean", false),
                            runBriefing = o.optBoolean("briefing", false),
                            speakLine = o.optString("speak", ""),
                            enabled = o.optBoolean("enabled", true),
                            scheduledHour = o.optInt("hour", -1),
                            scheduledMinute = o.optInt("min", 0)
                        )
                    )
                }
            }
        }.getOrDefault(defaults())
    }

    fun save(ctx: Context, list: List<RoutineItem>) {
        val arr = JSONArray()
        for (r in list) {
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("name", r.name)
                    .put("trigger", r.triggerPhrase)
                    .put("summary", r.summary)
                    .put("vol", r.volumePct)
                    .put("torch", when (r.torchOn) { true -> "on"; false -> "off"; null -> "none" })
                    .put("openApp", r.openApp)
                    .put("clean", r.runCleaner)
                    .put("briefing", r.runBriefing)
                    .put("speak", r.speakLine)
                    .put("enabled", r.enabled)
                    .put("hour", r.scheduledHour)
                    .put("min", r.scheduledMinute)
            )
        }
        VexiaPrefs.set(ctx, KEY, arr.toString())
    }

    fun matchByVoice(ctx: Context, lowText: String): RoutineItem? {
        return load(ctx).firstOrNull { r ->
            r.enabled && r.triggerPhrase.isNotBlank() && lowText.contains(NovaBrain.norm(r.triggerPhrase))
        }
    }

    /** Ejecuta las acciones reales configuradas en la rutina y devuelve los pasos ejecutados. */
    fun executeActions(ctx: Context, routine: RoutineItem, actions: DeviceActions): List<String> {
        val log = mutableListOf<String>()
        if (routine.volumePct in 0..100) {
            val mode = if (routine.volumePct == 0) "mute" else "media"
            val (actual, _) = actions.setVolume(mode, routine.volumePct)
            log.add("Volumen al $actual%")
        }
        if (routine.torchOn != null) {
            val ok = actions.setTorch(routine.torchOn)
            if (ok) log.add(if (routine.torchOn) "Linterna encendida" else "Linterna apagada")
        }
        if (routine.runCleaner) {
            val rep = DeviceCleaner.clean(ctx)
            log.add(String.format(java.util.Locale.US, "Limpieza: %.1f MB liberados", rep.freedMb))
        }
        if (routine.openApp.isNotBlank()) {
            val ok = actions.openApp(routine.openApp)
            if (ok) log.add("Abierta: ${routine.openApp}")
        }
        if (log.isEmpty()) log.add("Rutina ejecutada")
        return log
    }
}
