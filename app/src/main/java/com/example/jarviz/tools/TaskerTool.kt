package com.example.jarviz.tools

import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Definition eines vom Nutzer angelegten Tasker-Tools.
 *
 * Ein Tasker-Tool ist bewusst PARAMATERLOS: die KI löst es durch den Tag
 * <tasker:name></tasker:name> aus; das Tool sendet dann einen Broadcast-Intent
 * mit der Action com.example.jarviz.action.TASKER_<NAME>, an den extern
 * (z. B. ein Automationstool) reagiert werden kann.
 */
data class TaskerToolDef(
    val name: String,
    val description: String
) {
    companion object {
        /** Name muss aus reinen Buchstaben bestehen (a-z, A-Z) — wie vom Nutzer gefordert. */
        private val NAME_REGEX = Regex("^[a-zA-Z]+$")

        fun isValidName(name: String): Boolean = NAME_REGEX.matches(name)
    }
}

/**
 * Persistenz + Registry-Anbindung für nutzerdefinierte Tasker-Tools.
 * Gespeichert in denselben SharedPreferences wie [com.example.jarviz.AppSettings].
 */
object TaskerStore {
    private const val TAG = "TaskerStore"
    private const val PREFS_NAME = "jarviz_settings"
    private const val KEY_TASKER_TOOLS = "tasker_tools"

    /** Gespeicherte Tasker-Tools laden (schadfafte Einträge werden übersprungen). */
    fun load(context: Context): List<TaskerToolDef> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TASKER_TOOLS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = obj.optString("name", "")
                if (TaskerToolDef.isValidName(name)) {
                    TaskerToolDef(name, obj.optString("description", ""))
                } else null
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun save(context: Context, defs: List<TaskerToolDef>) {
        val arr = JSONArray()
        defs.forEach { def ->
            arr.put(JSONObject().put("name", def.name).put("description", def.description))
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TASKER_TOOLS, arr.toString())
            .apply()
    }

    /** Beim App-Start: alle gespeicherten Tasker-Tools in die ToolRegistry laden. */
    fun registerAll(context: Context) {
        load(context).forEach { def -> registerTool(context, def) }
    }

    /**
     * Neues Tasker-Tool anlegen (persistieren + registrieren).
     * @return false, wenn ein Tool mit diesem Namen (ignoriert Groß-/Kleinschreibung) existiert.
     */
    fun add(context: Context, def: TaskerToolDef): Boolean {
        if (!TaskerToolDef.isValidName(def.name)) return false
        val defs = load(context).toMutableList()
        if (defs.any { it.name.equals(def.name, ignoreCase = true) }) return false
        defs.add(def)
        save(context, defs)
        registerTool(context, def)
        Log.d(TAG, "Tasker-Tool hinzugefügt: <tasker:${def.name.lowercase()}>")
        return true
    }

    /** Tasker-Tool entfernen (aus Persistenz + Registry). @return false, wenn nicht vorhanden. */
    fun remove(context: Context, name: String): Boolean {
        val defs = load(context)
        val filtered = defs.filterNot { it.name.equals(name, ignoreCase = true) }
        if (filtered.size == defs.size) return false
        save(context, filtered)
        ToolRegistry.unregisterTool("tasker:${name.lowercase()}")
        Log.d(TAG, "Tasker-Tool entfernt: <tasker:${name.lowercase()}>")
        return true
    }

    private fun registerTool(context: Context, def: TaskerToolDef) {
        try {
            ToolRegistry.registerTool(TaskerTool(context.applicationContext, def))
        } catch (e: Throwable) {
            Log.w(TAG, "Tasker-Tool <${def.name}> konnte nicht registriert werden: ${e.message}")
        }
    }
}

/**
 * Ein vom Nutzer definiertes, paramaterloses Tasker-Tool.
 *
 * Tag: <tasker:name>. Beim Ausführen wird ein impliziter Broadcast-Intent mit
 * der Action com.example.jarviz.action.TASKER_<NAME> gesendet (Extras:
 * tasker_name, tasker_description) — explizit NICHT auf die eigene App
 * beschränkt, damit äußere Automationen (z. B. Tasker-Apps) lauschen können.
 */
class TaskerTool(
    private val appContext: Context,
    private val def: TaskerToolDef
) : Tool {

    /** Tag immer kleingeschrieben, damit <tasker:MeinTool> und <tasker:meintool> derselbe Tag sind. */
    override val tag: String = "tasker:${def.name.lowercase()}"

    /** Stufe 0 (HARMLESS): Der Nutzer hat dieses Tool selbst in den Einstellungen definiert. */
    override val securityLevel: ToolSecurityLevel = ToolSecurityLevel.HARMLESS

    override val description: String =
        def.description.ifBlank { "Vom Nutzer definiertes Tasker-Tool" }

    /** Bewusst paramaterlos — Tasker-Tools können keine Parameter annehmen. */
    override val parameters: Map<String, Any> = emptyMap()

    override val promptRules: String = ""

    override suspend fun execute(args: JSONObject, context: ToolContext): String =
        withContext(Dispatchers.IO) {
            try {
                val action = ACTION_PREFIX + def.name.uppercase()
                val intent = Intent(action).apply {
                    putExtra(EXTRA_TASKER_NAME, def.name)
                    putExtra(EXTRA_TASKER_DESCRIPTION, def.description)
                }
                appContext.sendBroadcast(intent)
                "OK: Tasker-Tool '${def.name}' ausgelöst — Intent mit Action $action gesendet."
            } catch (e: Exception) {
                val err = "Fehler bei '$tag': ${e.message ?: "Unbekannter Fehler"}"
                Log.e(TAG, err, e)
                err
            }
        }

    companion object {
        private const val TAG = "TaskerTool"
        const val ACTION_PREFIX = "com.example.jarviz.action.TASKER_"
        const val EXTRA_TASKER_NAME = "tasker_name"
        const val EXTRA_TASKER_DESCRIPTION = "tasker_description"
    }
}