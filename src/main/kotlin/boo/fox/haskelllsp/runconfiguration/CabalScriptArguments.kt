package boo.fox.haskelllsp.runconfiguration

internal fun cabalScriptResponseContents(
    scriptPath: String,
    scriptName: String,
    interpreterArguments: List<String>,
    programArguments: List<String>
): String {
    val main = programArguments.joinToString(separator = " ", transform = ::quoteGhciArgument)
    val arguments = interpreterArguments + listOf(
        "-ignore-dot-ghci",
        // The loose script and its imports aren't in the component's module list for --repl-no-load.
        "-Wno-missing-home-modules",
        "-main-is", "main",
        scriptPath,
        "-e", ":set prog ${quoteGhciArgument(scriptName)}",
        "-e", if (main.isEmpty()) ":main" else ":main $main"
    )
    // GHC response files have their own quoting, independent of GHCi's command syntax.
    return arguments.joinToString(separator = "\n", postfix = "\n") {
        "\"${it.replace("\\", "\\\\").replace("\"", "\\\"")}\""
    }
}

private fun quoteGhciArgument(value: String): String = buildString {
    append('"')
    for (ch in value) {
        when {
            ch == '"' || ch == '\\' -> append('\\').append(ch)
            ch.isISOControl() -> append('\\').append(ch.code).append("\\&")
            else -> append(ch)
        }
    }
    append('"')
}
