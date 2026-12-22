package boo.fox.haskelllsp.util

import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.util.SystemInfo
import com.intellij.util.EnvironmentUtil
import java.io.File
import java.nio.file.Paths
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object HaskellToolResolver {
    private val LOG = logger<HaskellToolResolver>()
    const val CABAL_EXECUTABLE_NAME_UNIX = "cabal"
    const val CABAL_EXECUTABLE_NAME_WIN = "cabal.exe"
    const val HDB_EXECUTABLE_NAME_UNIX = "hdb"
    const val HDB_EXECUTABLE_NAME_WIN = "hdb.exe"
    const val RUNGH_EXECUTABLE_NAME_UNIX = "runghc"
    const val RUNGH_EXECUTABLE_NAME_WIN = "runghc.exe"
    const val HPACK_EXECUTABLE_NAME_UNIX = "hpack"
    const val HPACK_EXECUTABLE_NAME_WIN = "hpack.exe"
    const val HLS_WRAPPER_NAME = "haskell-language-server-wrapper"
    const val HLS_DIRECT_NAME = "haskell-language-server"

    val HLS_CANDIDATE_NAMES: List<String> = if (SystemInfo.isWindows) {
        listOf("$HLS_WRAPPER_NAME.exe", "$HLS_DIRECT_NAME.exe")
    } else {
        listOf(HLS_WRAPPER_NAME, HLS_DIRECT_NAME)
    }

    private data class CachedDirenv(
        val env: Map<String, String>,
        val timestamp: Long
    )

    private data class CachedToolAvailability(
        val available: Boolean,
        val timestamp: Long
    )

    private val direnvCache = ConcurrentHashMap<String, CachedDirenv>()
    private const val DIRENV_CACHE_TTL_MS = 10_000L // 10 seconds

    private val hdbAvailabilityCache = ConcurrentHashMap<Pair<String?, String?>, CachedToolAvailability>()
    private const val HDB_AVAILABILITY_CACHE_TTL_MS = 10_000L // 10 seconds

    /**
     * Internal Nix derivation sandbox variables that should not be injected into interactive/runtime environments.
     */
    private val INTERNAL_NIX_VARS = setOf(
        "passAsFile",
        "builder",
        "buildCommandPath",
        "buildPhase",
        "phases",
        "preferLocalBuild",
        "__structuredAttrs",
        "depsBuildBuild",
        "depsBuildBuildPropagated",
        "depsBuildTarget",
        "depsBuildTargetPropagated",
        "depsHostHost",
        "depsHostHostPropagated",
        "depsTargetTarget",
        "depsTargetTargetPropagated",
        "doCheck",
        "doInstallCheck",
        "dontAddDisableDepTrack",
        "enableParallelBuilding",
        "enableParallelChecking",
        "enableParallelInstalling",
        "nativeBuildInputs",
        "buildInputs",
        "propagatedBuildInputs",
        "propagatedNativeBuildInputs",
        "strictDeps",
        "out",
        "outputs",
        "patches",
        "shell",
        "stdenv",
        "system"
    )

    fun findCabal(workDir: String? = null, customPath: String? = null): String? {
        val exeName = if (SystemInfo.isWindows) CABAL_EXECUTABLE_NAME_WIN else CABAL_EXECUTABLE_NAME_UNIX
        return findExecutable(exeName, workDir, customPath)
    }

    fun findHdb(workDir: String? = null, customPath: String? = null): String? {
        val exeName = if (SystemInfo.isWindows) HDB_EXECUTABLE_NAME_WIN else HDB_EXECUTABLE_NAME_UNIX
        return findExecutable(exeName, workDir, customPath)
    }

    /**
     * Checks whether `hdb` is available for [workDir]/[customPath], caching the
     * result briefly so frequent UI checks (gutter icons, menus) stay fast.
     */
    fun isHdbAvailable(workDir: String? = null, customPath: String? = null): Boolean {
        val key = workDir to customPath
        val now = System.currentTimeMillis()
        hdbAvailabilityCache[key]?.let { cached ->
            if (now - cached.timestamp < HDB_AVAILABILITY_CACHE_TTL_MS) {
                return cached.available
            }
        }
        val available = findHdb(workDir, customPath) != null
        hdbAvailabilityCache[key] = CachedToolAvailability(available, now)
        return available
    }

    fun findRunghc(workDir: String? = null, customPath: String? = null): String? {
        val exeName = if (SystemInfo.isWindows) RUNGH_EXECUTABLE_NAME_WIN else RUNGH_EXECUTABLE_NAME_UNIX
        return findExecutable(exeName, workDir, customPath)
    }

    fun findHpack(workDir: String? = null, customPath: String? = null): String? {
        val exeName = if (SystemInfo.isWindows) HPACK_EXECUTABLE_NAME_WIN else HPACK_EXECUTABLE_NAME_UNIX
        return findExecutable(exeName, workDir, customPath)
    }

    fun findHls(workDir: String? = null, customPath: String? = null): String? {
        // 1. If custom path is provided and executable, use it
        if (!customPath.isNullOrBlank()) {
            val customFile = File(customPath.trim())
            if (customFile.isFile && customFile.canExecute()) {
                return customFile.absolutePath
            }
            if (customFile.isDirectory) {
                for (name in HLS_CANDIDATE_NAMES) {
                    val candidate = Paths.get(customFile.absolutePath, name).toFile()
                    if (candidate.isFile && candidate.canExecute()) {
                        return candidate.absolutePath
                    }
                }
            }
        }

        // 2. Search for candidates in direnv environment and search paths
        for (candidateName in HLS_CANDIDATE_NAMES) {
            val found = findExecutable(candidateName, workDir, null)
            if (found != null) {
                return found
            }
        }

        // 3. Fallback: check for versioned haskell-language-server-* binaries
        val searchPaths = getSearchPaths(workDir)
        for (path in searchPaths) {
            try {
                val dir = File(path)
                if (dir.isDirectory) {
                    val matching = dir.listFiles { f ->
                        f.isFile && f.canExecute() && f.name.startsWith("haskell-language-server-")
                    }?.firstOrNull()
                    if (matching != null) {
                        return matching.absolutePath
                    }
                }
            } catch (_: Exception) {
            }
        }

        return null
    }

    fun findExecutable(exeName: String, workDir: String? = null, customPath: String? = null): String? {
        // 1. If custom path is provided and executable, use it
        if (!customPath.isNullOrBlank()) {
            val customFile = File(customPath.trim())
            if (customFile.isFile && customFile.canExecute()) {
                return customFile.absolutePath
            }
            if (customFile.isDirectory) {
                val candidate = Paths.get(customFile.absolutePath, exeName).toFile()
                if (candidate.isFile && candidate.canExecute()) {
                    return candidate.absolutePath
                }
            }
        }

        // 2. Check direnv environment if available for workDir
        if (workDir != null) {
            val direnvEnv = loadCleanDirenvEnvironment(workDir)
            direnvEnv?.get("PATH")?.let { direnvPath ->
                val found = findInPathString(direnvPath, exeName)
                if (found != null) {
                    return found
                }
            }
        }

        // 3. Search all standard search paths (System PATH, Nix, GHCup, Cabal, Stack, Homebrew, etc.)
        val searchPaths = getSearchPaths(workDir)
        return searchPaths.firstNotNullOfOrNull { path ->
            try {
                Paths.get(path, exeName).toFile().takeIf { it.isFile && it.canExecute() }?.absolutePath
            } catch (_: Exception) {
                null
            }
        }
    }

    fun getSearchPaths(workDir: String? = null): List<String> {
        val paths = LinkedHashSet<String>()

        // System environment PATH (IntelliJ EnvironmentUtil + JVM System.getenv)
        EnvironmentUtil.getValue("PATH")?.let { paths.addAll(it.split(File.pathSeparator)) }
        System.getenv("PATH")?.let { paths.addAll(it.split(File.pathSeparator)) }

        val home = System.getProperty("user.home") ?: ""
        val user = System.getProperty("user.name") ?: ""

        // Nix environment and profile locations
        if (home.isNotEmpty()) {
            paths.add("$home/.nix-profile/bin")
            paths.add("$home/.local/state/nix/profile/bin")
            paths.add("$home/.local/bin")
            paths.add("$home/.ghcup/bin")
            paths.add("$home/.cabal/bin")
            paths.add("$home/.stack/bin")
        }

        if (user.isNotEmpty()) {
            paths.add("/etc/profiles/per-user/$user/bin")
        }

        // Nix system locations
        paths.add("/run/current-system/sw/bin")
        paths.add("/nix/var/nix/profiles/default/bin")

        // Project-specific .direnv or nix directories
        if (workDir != null) {
            val direnvDir = File(workDir, ".direnv")
            if (direnvDir.isDirectory) {
                paths.add(File(direnvDir, "bin").absolutePath)
                direnvDir.listFiles()?.forEach { file ->
                    if (file.name.startsWith("flake-profile") || file.name.startsWith("nix-profile")) {
                        val binDir = File(file, "bin")
                        if (binDir.isDirectory) {
                            paths.add(binDir.absolutePath)
                        }
                    }
                }
            }
        }

        // Standard Unix / macOS Homebrew / MacPorts locations
        paths.add("/opt/homebrew/bin")
        paths.add("/opt/homebrew/sbin")
        paths.add("/opt/homebrew/opt/cabal-install/bin")
        paths.add("/opt/homebrew/opt/ghcup/bin")
        paths.add("/usr/local/bin")
        paths.add("/usr/local/sbin")
        paths.add("/usr/local/opt/cabal-install/bin")
        paths.add("/usr/local/opt/ghcup/bin")
        paths.add("/usr/bin")
        paths.add("/bin")
        paths.add("/opt/local/bin")

        // Windows specific locations
        if (SystemInfo.isWindows) {
            val localAppData = System.getenv("LOCALAPPDATA")
            val appData = System.getenv("APPDATA")
            val userProfile = System.getenv("USERPROFILE")

            if (!localAppData.isNullOrBlank()) {
                paths.add("$localAppData\\Programs\\ghcup\\bin")
                paths.add("$localAppData\\Programs\\stack")
            }
            if (!appData.isNullOrBlank()) {
                paths.add("$appData\\cabal\\bin")
                paths.add("$appData\\local\\bin")
            }
            if (!userProfile.isNullOrBlank()) {
                paths.add("$userProfile\\.ghcup\\bin")
                paths.add("$userProfile\\.cabal\\bin")
                paths.add("$userProfile\\.local\\bin")
            }
            paths.add("C:\\ghcup\\bin")
            paths.add("C:\\cabal\\bin")
        }

        return paths.filter { it.isNotBlank() }
    }

    private fun findInPathString(pathString: String, exeName: String): String? {
        val paths = pathString.split(File.pathSeparator)
        return paths.firstNotNullOfOrNull { dir ->
            try {
                Paths.get(dir.trim(), exeName).toFile().takeIf { it.isFile && it.canExecute() }?.absolutePath
            } catch (_: Exception) {
                null
            }
        }
    }

    fun hasDirenvConfig(workDir: String?): Boolean {
        if (workDir == null) return false
        var current: File? = File(workDir).absoluteFile
        var levels = 0
        while (current != null && levels < 5) {
            if (File(current, ".envrc").isFile || File(current, ".direnv").isDirectory) {
                return true
            }
            current = current.parentFile
            levels++
        }
        return false
    }

    fun findDirenvExecutable(): String? {
        val exeName = if (SystemInfo.isWindows) "direnv.exe" else "direnv"
        return findExecutable(exeName)
    }

    fun loadCleanDirenvEnvironment(workDir: String?): Map<String, String>? {
        val raw = loadDirenvEnvironment(workDir) ?: return null
        return raw.filterKeys { it !in INTERNAL_NIX_VARS }
    }

    fun loadDirenvEnvironment(workDir: String?): Map<String, String>? {
        if (workDir == null) return null
        val workDirFile = File(workDir)
        if (!workDirFile.exists()) return null

        if (!hasDirenvConfig(workDir)) {
            return null
        }

        val canonicalPath = try {
            workDirFile.canonicalPath
        } catch (_: Exception) {
            workDirFile.absolutePath
        }

        val now = System.currentTimeMillis()
        direnvCache[canonicalPath]?.let { cached ->
            if (now - cached.timestamp < DIRENV_CACHE_TTL_MS) {
                return cached.env
            }
        }

        val direnvExe = findDirenvExecutable() ?: return null

        try {
            val pb = ProcessBuilder(direnvExe, "export", "json")
                .directory(workDirFile)
                .redirectError(ProcessBuilder.Redirect.DISCARD)

            // Ensure ProcessBuilder environment has all system and Nix paths so direnv can find nix/bash
            val pbEnv = pb.environment()
            val existingPath = pbEnv["PATH"] ?: ""
            val allPaths = getSearchPaths(workDir)
            val combinedPath = (existingPath.split(File.pathSeparator) + allPaths)
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(File.pathSeparator)
            pbEnv["PATH"] = combinedPath

            val process = pb.start()

            val finished = process.waitFor(5000, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                return null
            }

            if (process.exitValue() != 0) {
                return null
            }

            val jsonOutput = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val envMap = parseFlatJsonStringMap(jsonOutput)
            if (envMap.isNotEmpty()) {
                direnvCache[canonicalPath] = CachedDirenv(envMap, now)
                return envMap
            }
        } catch (e: Exception) {
            LOG.debug("Failed to load direnv environment for $workDir", e)
        }

        return null
    }

    /**
     * Parses a flat JSON object where values are strings or nulls (as produced by `direnv export json`).
     * Uses a fast single-pass iterative scanner to avoid recursion and regex backtracking StackOverflowError on large environment maps.
     */
    internal fun parseFlatJsonStringMap(json: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        val trimmed = json.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
            return result
        }

        var i = 1
        val len = trimmed.length - 1

        while (i < len) {
            // Skip whitespace and commas
            while (i < len && (trimmed[i].isWhitespace() || trimmed[i] == ',')) {
                i++
            }
            if (i >= len || trimmed[i] == '}') break

            // Expect key starting with '"'
            if (trimmed[i] != '"') {
                i++
                continue
            }
            i++ // skip opening quote

            // Read key until unescaped '"'
            val keyBuilder = StringBuilder()
            while (i < len) {
                val c = trimmed[i]
                if (c == '\\' && i + 1 < len) {
                    keyBuilder.append(unescapeChar(trimmed[i + 1]))
                    i += 2
                } else if (c == '"') {
                    i++ // skip closing quote
                    break
                } else {
                    keyBuilder.append(c)
                    i++
                }
            }
            val key = keyBuilder.toString()

            // Skip whitespace and ':'
            while (i < len && (trimmed[i].isWhitespace() || trimmed[i] == ':')) {
                i++
            }
            if (i >= len) break

            // Check value: string ('"'), null, or other scalar
            if (trimmed[i] == '"') {
                i++ // skip opening quote
                val valueBuilder = StringBuilder()
                while (i < len) {
                    val c = trimmed[i]
                    if (c == '\\' && i + 1 < len) {
                        val next = trimmed[i + 1]
                        if (next == 'u' && i + 5 < len) {
                            val hex = trimmed.substring(i + 2, i + 6)
                            hex.toIntOrNull(16)?.let { valueBuilder.append(it.toChar()) } ?: valueBuilder.append("\\u").append(hex)
                            i += 6
                        } else {
                            valueBuilder.append(unescapeChar(next))
                            i += 2
                        }
                    } else if (c == '"') {
                        i++ // skip closing quote
                        break
                    } else {
                        valueBuilder.append(c)
                        i++
                    }
                }
                result[key] = valueBuilder.toString()
            } else if (trimmed.startsWith("null", i)) {
                i += 4
                // null value is skipped
            } else {
                // Skip until delimiter
                while (i < len && trimmed[i] != ',' && trimmed[i] != '}') {
                    i++
                }
            }
        }

        return result
    }

    private fun unescapeChar(c: Char): Char = when (c) {
        'n' -> '\n'
        'r' -> '\r'
        't' -> '\t'
        'b' -> '\b'
        'f' -> '\u000C'
        '\\' -> '\\'
        '"' -> '"'
        '/' -> '/'
        else -> c
    }
}
