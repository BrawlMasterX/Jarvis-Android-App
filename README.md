Jarvis Android APP
This is an digital assistent running locally on your smartphone. you can import any model you want with an .gguf file. With that model you can chat like with chatgpt or claude. 
But it doesn't support file upload.

As an AI i would suggest you qwen2.5-3b-instruct 
https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF
I have an s25 and IT Runs with around 20 Tokens per sekond

Tools, kann man selber einfach hinzufügen.
Du erstellst einfach eine neue .kt-Datei im Ordner com/example/jarvis/tools (z. B. MyNewTool.kt) nach dem gewohnten Muster:

    package com.example.jarvis.tools
    
    import org.json.JSONObject
    
    class MyNewTool : Tool {
        override val tag: String = "my:newtool"
        override val description: String = "Beschreibung für die KI..."
        override val parameters: Map<String, Any> = mapOf(
            "param1" to mapOf("type" to "string", "description" to "Beschreibung")
        )
    
        override suspend fun execute(args: JSONObject, context: ToolContext): String {
            val value = args.optString("param1", "")
            return "Ergebnis mit $value"
        }
    }
