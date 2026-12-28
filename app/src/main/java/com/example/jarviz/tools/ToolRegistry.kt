package com.example.jarviz.tools

import android.util.Log
import java.io.File
import java.net.URL
import java.util.Enumeration
import java.util.concurrent.ConcurrentHashMap
import java.util.jar.JarFile

/**
 * Registrierungsstelle für Tools.
 * Entdeckt automatisch alle Tool-Klassen im Package com.example.jarviz.tools,
 * sodass neue Tool-Dateien ohne manuelle Registrierung oder Imports genutzt werden können.
 */
object ToolRegistry {
    private const val TAG = "ToolRegistry"
    // Thread-sichere Registry: Tools können aus verschiedenen Coroutines/Threads
    // registriert und gelesen werden (Discovery + Laufzeit-Zugriffe).
    private val tools = ConcurrentHashMap<String, Tool>()
    private val stateTags = mutableSetOf<String>()

    init {
        discoverAndRegisterTools()
        // State-Tags (z. B. think:active) aus ThinkModeState registrieren, damit sie
        // wie Tools im Textverlauf erkannt und aus der Anzeige bereinigt werden.
        ThinkModeState.stateTags().forEach { registerStateTag(it) }
    }

    private fun safeLogD(tag: String, msg: String) {
        try {
            Log.d(tag, msg)
        } catch (_: Throwable) {
            println("[$tag] $msg")
        }
    }

    /**
     * Entdeckt automatisch alle Tool-Klassen im Package com.example.jarviz.tools
     * und registriert sie in der Registry.
     */
    fun discoverAndRegisterTools() {
        try {
            val packageName = "com.example.jarviz.tools"
            val path = packageName.replace('.', '/')
            val classLoader = Thread.currentThread().contextClassLoader ?: ToolRegistry::class.java.classLoader
            val resources: Enumeration<URL> = classLoader.getResources(path)

            val classNames = mutableSetOf<String>()

            while (resources.hasMoreElements()) {
                val resource = resources.nextElement()
                val urlString = resource.toString()
                safeLogD(TAG, "Untersuche Tool-Resource: $urlString")

                if (urlString.startsWith("file:")) {
                    try {
                        val file = File(resource.toURI())
                        if (file.exists()) {
                            findClassesInDir(file, packageName, classNames)
                        }
                    } catch (_: Throwable) {
                        try {
                            val file = File(resource.file)
                            if (file.exists()) {
                                findClassesInDir(file, packageName, classNames)
                            }
                        } catch (_: Throwable) {}
                    }
                } else if (urlString.contains("jar!")) {
                    try {
                        val jarPath = urlString.substringBefore("!").substringAfter("file:")
                        val jarFile = JarFile(File(jarPath))
                        val entries = jarFile.entries()
                        while (entries.hasMoreElements()) {
                            val entry = entries.nextElement()
                            val name = entry.name
                            if (name.startsWith(path) && name.endsWith(".class")) {
                                val className = name.substringBefore(".class").replace('/', '.')
                                classNames.add(className)
                            }
                        }
                    } catch (_: Throwable) {}
                }
            }

            // EXPLIZITE TOOL-LISTE = PRIMÄRE, VERLÄSSICHE QUELLE DER REGISTRIERUNG.
            // Auf dem Gerät liegt die App als einzelne DEX-Datei im APK — das
            // Verzeichnis-Scanning darüber findet auf dem Device grundsätzlich nichts.
            // => JEDES neue Tool MUSS hier eingetragen werden, sonst registriert es
            //    auf dem Gerät nicht! (Reflection-Discovery ist nur Best-Effort für
            //    Exploded-Classpaths wie Unit-Tests/IDE.)
            classNames.add("com.example.jarviz.tools.WebSearchTool")
            classNames.add("com.example.jarviz.tools.ImageSearchTool")
            classNames.add("com.example.jarviz.tools.OpenUrlTool")
            classNames.add("com.example.jarviz.tools.GetTimeTool")
            classNames.add("com.example.jarviz.tools.MathSolveTool")
            classNames.add("com.example.jarviz.tools.UnitConvertTool")
            classNames.add("com.example.jarviz.tools.RandomIntTool")


            for (className in classNames) {
                try {
                    val clazz = Class.forName(className, false, classLoader)
                    if (Tool::class.java.isAssignableFrom(clazz) &&
                        clazz != Tool::class.java &&
                        !clazz.isInterface &&
                        !java.lang.reflect.Modifier.isAbstract(clazz.modifiers)
                    ) {
                        val constructor = clazz.getDeclaredConstructor()
                        constructor.isAccessible = true
                        val tool = constructor.newInstance() as Tool
                        registerTool(tool)
                    }
                } catch (e: Throwable) {
                    safeLogD(TAG, "Konnte Tool-Klasse $className nicht laden: ${e.message}")
                }
            }
        } catch (e: Throwable) {
            safeLogD(TAG, "Fehler bei automatischer Tool-Entdeckung: ${e.message}")
        }

        if (tools.isEmpty()) {
            registerToolSafely { WebSearchTool() }
            registerToolSafely { ImageSearchTool() }
            registerToolSafely { OpenUrlTool() }
            registerToolSafely { GetTimeTool() }
            registerToolSafely { MathSolveTool() }
            registerToolSafely { UnitConvertTool() }
            registerToolSafely { RandomIntTool() }
        }
    }

    private fun findClassesInDir(dir: File, packageName: String, classNames: MutableSet<String>) {
        val files = dir.listFiles() ?: return
        for (file in files) {
            if (file.isDirectory) {
                findClassesInDir(file, "$packageName.${file.name}", classNames)
            } else if (file.name.endsWith(".class")) {
                val className = "$packageName.${file.name.substringBefore(".class")}"
                classNames.add(className)
            }
        }
    }

    private fun registerToolSafely(factory: () -> Tool) {
        try {
            registerTool(factory())
        } catch (_: Throwable) {}
    }

    /**
     * Registriert ein neues Tool dynamisch (z.B. für dynamische Custom Tools in Tests).
     */
    fun registerTool(tool: Tool) {
        tools[tool.tag] = tool
        safeLogD(TAG, "Tool registriert: <${tool.tag}>")
    }

    /**
     * Entfernt ein Tool wieder aus der Registry (z. B. beim Löschen eines
     * nutzerdefinierten Tasker-Tools über die Einstellungen).
     */
    fun unregisterTool(tag: String) {
        tools.remove(tag)
        safeLogD(TAG, "Tool entfernt: <$tag>")
    }

    /**
     * Registriert einen State-Tag, der bei der Tool-Erkennung berücksichtigt werden soll.
     */
    fun registerStateTag(tag: String) {
        stateTags.add(tag)
    }

    /**
     * Entfernt einen State-Tag.
     */
    fun unregisterStateTag(tag: String) {
        stateTags.remove(tag)
    }

    fun getTool(tag: String): Tool? = tools[tag]

    fun getRegisteredTools(): List<Tool> = tools.values.toList()

    fun getAllTags(): Set<String> = tools.keys + stateTags

    /**
     * NUR echte Tool-Tags (ohne State-Tags). Diese Schließ-Tags dürfen als
     * Stop-Sequenzen an den Server gehen und einen Client-Hard-Stop auslösen —
     * State-Tags (z.B. <think:active>) NIEMALS, sonst wird die Antwort der KI
     * genau dort abgeschnitten, wo sie den State wechselt.
     */
    fun getToolTags(): Set<String> = tools.keys.toSet()

    /** Nur State-Tags (ohne echte Tools). */
    fun getStateTags(): Set<String> = stateTags.toSet()
}
