package boo.fox.haskelllsp.project

enum class HaskellProjectType(val displayName: String, val description: String) {
    EXECUTABLE("Executable", "A standalone Haskell application with an executable"),
    LIBRARY("Library", "A reusable Haskell library package"),
    EXECUTABLE_AND_LIBRARY("Executable and Library", "A Haskell library package with an executable and test suite");

    override fun toString(): String = displayName
}

enum class HaskellLanguageEdition(val displayName: String) {
    GHC2021("GHC2021"),
    GHC2024("GHC2024"),
    HASKELL2010("Haskell2010");

    override fun toString(): String = displayName
}

data class HaskellProjectConfig(
    val name: String = "my-haskell-project",
    val projectType: HaskellProjectType = HaskellProjectType.EXECUTABLE,
    val languageEdition: HaskellLanguageEdition = HaskellLanguageEdition.GHC2021,
    val includeTests: Boolean = true,
    val useHpack: Boolean = false,
    val addNixFlake: Boolean = false,
    val addDirenv: Boolean = true,
    val author: String = "Haskell Developer"
) {
    val cabalPackageName: String
        get() = sanitizePackageName(name)

    val moduleName: String
        get() = sanitizeModuleName(name)

    val cabalFileName: String
        get() = "$cabalPackageName.cabal"

    companion object {
        fun sanitizePackageName(rawName: String): String {
            val trimmed = rawName.trim().lowercase()
            val replaced = trimmed.replace(Regex("[^a-z0-9-]+"), "-")
                .replace(Regex("-+"), "-")
                .trim('-')
            if (replaced.isEmpty()) {
                return "haskell-project"
            }
            return if (!replaced[0].isLetter()) {
                "p-$replaced".trimEnd('-')
            } else {
                replaced
            }
        }

        fun sanitizeModuleName(rawName: String): String {
            val parts = rawName.split(Regex("[^a-zA-Z0-9]+")).filter { it.isNotEmpty() }
            if (parts.isEmpty()) return "MyLib"
            val capitalized = parts.joinToString("") { part ->
                part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
            return if (capitalized.isEmpty() || !capitalized[0].isLetter()) {
                "Lib$capitalized"
            } else {
                capitalized
            }
        }
    }
}
