package boo.fox.haskelllsp.debug

/**
 * Builds and parses the DAP `launch` parameters understood by `hdb`
 * (see https://well-typed.github.io/haskell-debugger/):
 * `projectRoot`, `entryFile`, `entryPoint`, `entryArgs`, `extraGhcArgs`.
 *
 * Kept free of IntelliJ platform types so it can be unit-tested directly.
 */
object HaskellDebugLaunchParameters {

    const val DEFAULT_ENTRY_POINT = "main"

    /** Placeholders understood by LSP4IJ's LaunchUtils substitution. */
    const val FILE_PLACEHOLDER = "\${file}"
    const val WORKSPACE_FOLDER_PLACEHOLDER = "\${workspaceFolder}"

    /** Default launch configuration JSON (with LSP4IJ placeholders) used as the predefined configuration. */
    val DEFAULT_LAUNCH_JSON: String = buildLaunchJson()

    data class ParsedLaunchParameters(
        val entryPoint: String = DEFAULT_ENTRY_POINT,
        val entryArgs: List<String> = emptyList(),
        val extraGhcArgs: List<String> = emptyList()
    )

    fun buildParameters(
        file: String,
        workspaceFolder: String,
        entryPoint: String = DEFAULT_ENTRY_POINT,
        entryArgs: List<String> = emptyList(),
        extraGhcArgs: List<String> = emptyList()
    ): MutableMap<String, Any> {
        val params = LinkedHashMap<String, Any>()
        params["projectRoot"] = workspaceFolder
        params["entryFile"] = relativizeEntryFile(file, workspaceFolder)
        params["entryPoint"] = entryPoint.ifBlank { DEFAULT_ENTRY_POINT }
        params["entryArgs"] = ArrayList(entryArgs)
        params["extraGhcArgs"] = ArrayList(extraGhcArgs)
        return params
    }

    fun buildLaunchJson(
        entryPoint: String = DEFAULT_ENTRY_POINT,
        entryArgs: List<String> = emptyList(),
        extraGhcArgs: List<String> = emptyList()
    ): String {
        fun stringArray(values: List<String>): String =
            values.joinToString(", ", "[", "]") { "\"${escapeJson(it)}\"" }

        return """
        {
          "projectRoot": "$WORKSPACE_FOLDER_PLACEHOLDER",
          "entryFile": "$FILE_PLACEHOLDER",
          "entryPoint": "${escapeJson(entryPoint.ifBlank { DEFAULT_ENTRY_POINT })}",
          "entryArgs": ${stringArray(entryArgs)},
          "extraGhcArgs": ${stringArray(extraGhcArgs)}
        }
        """.trimIndent()
    }

    /**
     * Parses [entryPoint] / [entryArgs] / [extraGhcArgs] back out of a launch JSON
     * produced by [buildLaunchJson] (or edited by hand). Unknown/missing fields
     * fall back to the defaults.
     */
    fun parseLaunchJson(json: String?): ParsedLaunchParameters {
        if (json.isNullOrBlank()) return ParsedLaunchParameters()
        val entryPoint = extractStringField(json, "entryPoint")
            ?.takeIf { it.isNotBlank() } ?: DEFAULT_ENTRY_POINT
        return ParsedLaunchParameters(
            entryPoint = entryPoint,
            entryArgs = extractStringArrayField(json, "entryArgs"),
            extraGhcArgs = extractStringArrayField(json, "extraGhcArgs")
        )
    }

    /**
     * Returns [file] relative to [workspaceFolder] when it lives underneath it,
     * otherwise the (separator-normalized) absolute [file] — `hdb` accepts both.
     */
    fun relativizeEntryFile(file: String, workspaceFolder: String): String {
        if (file.isBlank()) return file
        val normalizedFile = file.replace('\\', '/')
        val normalizedWorkspace = workspaceFolder.replace('\\', '/').trimEnd('/')
        if (normalizedWorkspace.isEmpty()) return normalizedFile
        val prefix = "$normalizedWorkspace/"
        // Case-insensitive comparison for Windows-style paths (drive letters, UNC).
        val matches = if (normalizedFile.contains(':') || file.contains('\\')) {
            normalizedFile.startsWith(prefix, ignoreCase = true)
        } else {
            normalizedFile.startsWith(prefix)
        }
        return if (matches) normalizedFile.substring(prefix.length) else normalizedFile
    }

    fun escapeJson(value: String): String = buildString {
        for (c in value) {
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(c)
            }
        }
    }

    private fun extractStringField(json: String, field: String): String? {
        val match = Regex("\"$field\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(json) ?: return null
        return unescapeJson(match.groupValues[1])
    }

    private fun extractStringArrayField(json: String, field: String): List<String> {
        val match = Regex("\"$field\"\\s*:\\s*\\[([^\\]]*)\\]").find(json) ?: return emptyList()
        return Regex("\"((?:\\\\.|[^\"\\\\])*)\"").findAll(match.groupValues[1])
            .map { unescapeJson(it.groupValues[1]) }
            .toList()
    }

    private fun unescapeJson(value: String): String = buildString {
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) {
                when (val next = value[i + 1]) {
                    'n' -> append('\n')
                    'r' -> append('\r')
                    't' -> append('\t')
                    else -> append(next)
                }
                i += 2
            } else {
                append(c)
                i++
            }
        }
    }
}
