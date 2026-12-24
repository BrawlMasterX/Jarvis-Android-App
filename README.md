Jarvis Android APP
This is an digital assistent running locally on your smartphone. you can import any model you want with an .gguf file. With that model you can chat like with chatgpt or claude. 
But it doesn't support file upload.

As an AI i would suggest you qwen2.5-3b-instruct 
https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF
I have an s25 and IT Runs with around 20 Tokens per sekond

Tools, kann man selber einfach hinzufügen.
Du erstellst einfach eine neue .kt-Datei im Ordner com/example/jarvis/tools (z. B. MyNewTool.kt) nach dem gewohnten Muster:

    package com.example.jarvis.tools

    import android.util.Log
    import kotlinx.coroutines.Dispatchers
    import kotlinx.coroutines.withContext
    import org.json.JSONObject
    
    class MyNewTool : Tool {
    
        private val TAG = "MyNewTool"
    
        override val tag: String = "my:newtool"
        override val description: String = "Beschreibung für die KI..."
        override val parameters: Map<String, Any> = mapOf(
            ToolArgs.CANONICAL_KEY to mapOf(
                "type" to "string",
                "description" to "Beschreibung des Eingabewerts"
            )
        )
    
        override suspend fun execute(args: JSONObject, context: ToolContext): String {
            val input = (ToolArgs.extractValue(args) ?: "").trim()
            Log.d(TAG, "$TAG.execute aufgerufen mit input='$input'")
    
            if (input.isBlank()) {
                val err = ToolArgs.invalidArgsFeedback(tag)
                Log.w(TAG, err)
                throw IllegalArgumentException(err)
            }
    
            return withContext(Dispatchers.IO) {
                try {
                    // Hier deine eigentliche Tool-Logik einbauen
                    "Ergebnis für: $input"
                } catch (e: Exception) {
                    val err = "Fehler bei '$tag' für '$input': ${e.message ?: "Unbekannter Fehler"}"
                    Log.e(TAG, err, e)
                    err
                }
            }
        }
    }
