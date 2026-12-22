package boo.fox.haskelllsp.debug

import boo.fox.haskelllsp.language.HaskellFileType
import boo.fox.haskelllsp.settings.HaskellLspSettings
import boo.fox.haskelllsp.util.HaskellToolResolver
import boo.fox.haskelllsp.wsl.WslSupport
import com.intellij.execution.ExecutionException
import com.intellij.execution.configurations.RunConfigurationOptions
import com.intellij.execution.process.ProcessHandler
import com.intellij.execution.runners.ExecutionEnvironment
import com.intellij.execution.wsl.WSLCommandLineOptions
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.vfs.VirtualFile
import com.redhat.devtools.lsp4ij.dap.DAPDebugProcess
import com.redhat.devtools.lsp4ij.dap.DebugMode
import com.redhat.devtools.lsp4ij.dap.client.DAPClient
import com.redhat.devtools.lsp4ij.dap.client.LaunchUtils
import com.redhat.devtools.lsp4ij.dap.configurations.DAPRunConfigurationOptions
import com.redhat.devtools.lsp4ij.dap.definitions.DebugAdapterServerDefinition
import com.redhat.devtools.lsp4ij.dap.descriptors.DebugAdapterDescriptor
import com.redhat.devtools.lsp4ij.dap.descriptors.ServerReadyConfig
import com.redhat.devtools.lsp4ij.settings.ServerTrace
import org.eclipse.lsp4j.debug.InitializeRequestArguments
import java.io.File
import java.nio.file.Paths

/**
 * Starts the haskell-debugger (`hdb server`) for a debug session.
 *
 * `hdb` is driven in socket mode (the same way the VS Code Haskell Debugger
 * extension drives it): LSP4IJ picks a free port, substitutes `${port}` in the
 * command, waits for the ready line on stdout, then speaks DAP over TCP.
 *
 * The internal interpreter is always used: LSP4IJ 0.13.0 does not implement the
 * DAP `runInTerminal` reverse request that `hdb` needs for the external
 * interpreter, and with the internal interpreter the debuggee's stdout/stderr
 * still reach the console as DAP `output` events.
 */
class HaskellDebugAdapterDescriptor(
    options: RunConfigurationOptions,
    environment: ExecutionEnvironment,
    serverDefinition: DebugAdapterServerDefinition?
) : DebugAdapterDescriptor(options, environment, serverDefinition) {

    companion object {
        /** Exact prefix of the line `hdb server` prints once it is listening. */
        const val SERVER_READY_PATTERN = "Running DAP server on "
        const val SERVER_ID = "haskellDebugAdapter"
    }

    private fun dapOptions(): DAPRunConfigurationOptions? = options as? DAPRunConfigurationOptions

    private fun resolveWorkingDirectory(): String {
        dapOptions()?.workingDirectory?.takeIf { it.isNotBlank() }?.let { return it }
        environment.project.basePath?.let { return it }
        environment.project.guessProjectDir()?.let { return it.path }
        return "."
    }

    @Throws(ExecutionException::class)
    override fun startServer(): ProcessHandler {
        val workDir = resolveWorkingDirectory()
        val wslInfo = WslSupport.detectWsl(workDir)
        val customPath = HaskellLspSettings.getInstance().hdbPath.takeIf { it.isNotBlank() }

        val hdbExecutable = if (wslInfo != null) {
            (customPath ?: HaskellToolResolver.HDB_EXECUTABLE_NAME_UNIX)
        } else {
            HaskellToolResolver.findHdb(workDir, customPath) ?: throw ExecutionException(
                "Cannot find the Haskell debugger executable 'hdb' for directory '$workDir'. " +
                        "Please ensure haskell-debugger is installed (it needs GHC 9.14 or newer on PATH) " +
                        "or configure its path in Settings | Tools | Haskell LSP."
            )
        }

        val quotedExe = if (hdbExecutable.contains(' ')) "\"$hdbExecutable\"" else hdbExecutable
        val command = "$quotedExe server --port \${port} --internal-interpreter"
        val commandLine = createStartServerCommandLine(command)

        if (wslInfo == null) {
            commandLine.workDirectory = File(workDir)
            // `hdb` locates the GHC matching its build from PATH; apply the
            // project direnv environment so nix/direnv-provided GHCs are found.
            HaskellToolResolver.loadCleanDirenvEnvironment(workDir)?.let { env ->
                if (env.isNotEmpty()) commandLine.withEnvironment(env)
            }
            return startServer(commandLine)
        }

        val wslOptions = WSLCommandLineOptions()
        wslInfo.distribution.getWslPath(Paths.get(workDir))?.let { wslOptions.setRemoteWorkingDirectory(it) }
        val patched = wslInfo.distribution.patchCommandLine(commandLine, environment.project, wslOptions)
        return startServer(patched)
    }

    override fun getDapParameters(): MutableMap<String, Any> {
        val dapOptions = dapOptions()
        val stored = dapOptions?.let { LaunchUtils.getDapParameters(it) }
        val params: MutableMap<String, Any> = if (!stored.isNullOrEmpty()) {
            LinkedHashMap(stored)
        } else {
            val file = dapOptions?.file ?: ""
            val workspace = dapOptions?.workingDirectory?.takeIf { it.isNotBlank() }
                ?: environment.project.basePath ?: ""
            HaskellDebugLaunchParameters.buildParameters(file, workspace)
        }
        convertPathsForWsl(params)
        return params
    }

    /**
     * Inside WSL, `hdb` must receive Linux paths for `projectRoot`/`entryFile`;
     * already-relative entry files stay relative to the converted project root.
     */
    private fun convertPathsForWsl(params: MutableMap<String, Any>) {
        val wslInfo = WslSupport.detectWsl(resolveWorkingDirectory()) ?: return
        (params["projectRoot"] as? String)?.let { projectRoot ->
            params["projectRoot"] =
                wslInfo.distribution.getWslPath(Paths.get(projectRoot)) ?: projectRoot
        }
        (params["entryFile"] as? String)?.let { entryFile ->
            val path = Paths.get(entryFile)
            if (path.isAbsolute) {
                params["entryFile"] = wslInfo.distribution.getWslPath(path) ?: entryFile
            }
        }
    }

    override fun createInitializeRequestArguments(
        dapParameters: MutableMap<String, Any>
    ): InitializeRequestArguments {
        val arguments = super.createInitializeRequestArguments(dapParameters)
        // LSP4IJ 0.13.0 cannot service `runInTerminal`; keep `hdb` from asking.
        arguments.setSupportsRunInTerminalRequest(false)
        return arguments
    }

    override fun createClient(
        debugProcess: DAPDebugProcess,
        dapParameters: MutableMap<String, Any>,
        isDebug: Boolean,
        debugMode: DebugMode,
        serverTrace: ServerTrace,
        parentClient: DAPClient?
    ): DAPClient =
        HaskellDebugClient(debugProcess, dapParameters, isDebug, debugMode, serverTrace, parentClient)

    override fun getServerReadyConfig(debugMode: DebugMode): ServerReadyConfig =
        ServerReadyConfig(SERVER_READY_PATTERN)

    override fun getFileType(): FileType = HaskellFileType.INSTANCE

    /**
     * Debuggability is decided in code (shared with the factory) rather than via
     * LSP4IJ `languageMapping`/`fileNamePatternMapping` extension points: those
     * are shared with the LSP server registry, which logs
     * "server 'haskellDebugAdapter' ... not available" warnings for a DAP-only id.
     */
    override fun isDebuggableFile(file: VirtualFile, project: Project): Boolean =
        isHaskellDebuggableFile(file) && isHdbAvailableForProject(project)
}

/** A file is debuggable if it is a Haskell source file (`.hs`/`.lhs` or Haskell file type). */
internal fun isHaskellDebuggableFile(file: VirtualFile): Boolean {
    if (file.fileType == HaskellFileType.INSTANCE) return true
    val extension = file.extension?.lowercase()
    return extension == "hs" || extension == "lhs"
}

/**
 * Returns whether `hdb` is available for [project]. WSL projects are assumed
 * debuggable because `hdb` runs inside WSL rather than on the host.
 */
internal fun isHdbAvailableForProject(
    project: Project,
    hdbAvailabilityChecker: (workDir: String?, customPath: String?) -> Boolean =
        HaskellToolResolver::isHdbAvailable
): Boolean {
    val workDir = project.basePath?.takeIf { it.isNotBlank() }
        ?: project.guessProjectDir()?.path?.takeIf { it.isNotBlank() }
    if (workDir != null && WslSupport.detectWsl(workDir) != null) {
        return true
    }
    val customPath = HaskellLspSettings.getInstance().hdbPath.takeIf { it.isNotBlank() }
    return hdbAvailabilityChecker(workDir, customPath)
}
