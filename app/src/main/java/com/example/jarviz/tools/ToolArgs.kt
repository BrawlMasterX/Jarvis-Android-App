package com.example.jarviz.tools

import org.json.JSONObject

/**
 * Zentrale, einheitliche Handhabung der Tool-Argumente fuer ALLE Tools.
 *
 * Motivation: Kleine lokale Modelle verwechseln unterschiedliche Schluesselnamen
 * zwischen Tools ("title" beim Titel-Tool, "query" beim Such-Tool) und liefern
 * dadurch fehlerhafte Argumente. Deshalb gilt fuer alle Tools EIN kanonischer
 * Schluessel [CANONICAL_KEY] ("text") - der System-Prompt dokumentiert genau
 * dieses Format. Zusaetzlich wird eine feste, gemeinsame Alias-Liste toleriert:
 * Egal ob die KI "title", "query", "q", "value", ... als Key liefert, der Wert
 * landet IMMER unter demselben kanonischen Schluessel.
 *
 * Ist das Argument der KI nicht valide (kein gueltiges JSON mit erkennbarem
 * Text-Wert), wird eine korrigierende Fehlermeldung ans Modell zurueckgegeben
 * ([invalidArgsFeedback]), damit die KI ihren Fehler im naechsten Durchlauf
 * selbst merkt und korrigiert.
 */
object ToolArgs {

    /** Einheitlicher, kanonischer Schluessel fuer das Argument ALLER Tools. */
    const val CANONICAL_KEY: String = "text"

    /**
     * Feste, gemeinsame Alias-Liste (alles wird kleinschreiblich verglichen).
     * Gilt fuer jedes Tool - ein Key, das gleiche Mapping ueberall.
     */
    val ACCEPTED_ALIASES: Set<String> = setOf(
        CANONICAL_KEY,
        "title", "query", "q", "search", "suchbegriff",
        "value", "name", "input", "param", "params", "parameter",
        "newtitle", "new_title", "new-title",
        "chatname", "chat_title", "chat-title",
        "url", "link", "href", "webpage", "site"
    )

    /** Prueft, ob ein Key (egal in welcher Schreibweise) als Wert-Alias gilt. */
    fun isAliasKey(key: String): Boolean = key.lowercase().trim() in ACCEPTED_ALIASES

    /**
     * Extrahiert den Wert aus beliebigen Tool-Args, egal unter welchem (tolerierten)
     * Key das Modell ihn liefert. Sucht rekursiv in verschachtelten Objekten.
     * Liefert null, wenn kein erkennbarer Wert gefunden wurde.
     */
    fun extractValue(args: JSONObject?): String? {
        if (args == null) return null

        // 1. Kanonischer Key hat Vorrang (case-insensitive).
        for (key in args.keys()) {
            if (key.equals(CANONICAL_KEY, ignoreCase = true)) {
                val value = args.opt(key)
                if (value is JSONObject) {
                    extractValue(value)?.let { return it }
                } else {
                    val asString = value?.toString()?.trim().orEmpty()
                    if (asString.isNotBlank() && asString != "null") return asString
                }
            }
        }

        // 2. Beliebige Alias-Keys (verschachtelte Objekte werden durchsucht).
        for (key in args.keys()) {
            if (isAliasKey(key)) {
                val value = args.opt(key)
                if (value is JSONObject) {
                    extractValue(value)?.let { return it }
                } else {
                    val asString = value?.toString()?.trim().orEmpty()
                    if (asString.isNotBlank() && asString != "null") return asString
                }
            }
        }
        return null
    }

    /**
     * Kanonisiert die Args: Der erkannte Wert landet unter [CANONICAL_KEY].
     * Zusaetzliche Felder (z. B. "options") bleiben erhalten. Wird der Wert nicht
     * erkannt, bleiben die Original-Args un veraendert - das Tool kann dann eine
     * korrigierende Fehlermeldung ans Modell zurueckgeben.
     */
    fun canonicalize(args: JSONObject?): JSONObject? {
        if (args == null) return null
        val value = extractValue(args) ?: return args

        val canonical = JSONObject()
        for (key in args.keys()) {
            if (!isAliasKey(key) && !key.equals(CANONICAL_KEY, ignoreCase = true)) {
                canonical.put(key, args.opt(key))
            }
        }
        canonical.put(CANONICAL_KEY, value)
        return canonical
    }

    /**
     * Korrigierende Fehlermeldung, die dem Modell zurueckgespielt wird, wenn die
     * Argumente eines Tool-Aufrufs ungueltig sind (kaputtes JSON o. a.). Sie soll
     * die KI explizit_make ihren Fehler merken und das JSON korrigieren.
     */
    fun invalidArgsFeedback(tag: String): String =
        "FEHLER: Der Aufruf <$tag> enthielt ungueltige Argumente (kein gueltiges JSON mit Text-Wert). " +
        "Erwartetes Format: <$tag>{\"${'$'}{CANONICAL_KEY}\":\"...\"}</$tag>. " +
        "Korrigiere das JSON exakt in diesem Format und wiederhole den Aufruf."
}