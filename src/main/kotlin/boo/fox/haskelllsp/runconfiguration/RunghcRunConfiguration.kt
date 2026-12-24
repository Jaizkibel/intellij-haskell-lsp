package boo.fox.haskelllsp.runconfiguration

import boo.fox.haskelllsp.settings.HaskellLspSettings
import boo.fox.haskelllsp.util.HaskellToolResolver
import boo.fox.haskelllsp.wsl.WslSupport
import com.intellij.execution.DefaultExecutionResult
import com.intellij.execution.ExecutionException
import com.intellij.execution.ExecutionResult
import com.intellij.execution.Executor
import com.intellij.execution.configurations.*
import com.intellij.execution.process.*
import com.intellij.execution.runners.ExecutionEnvironment
import com.intellij.execution.runners.ProgramRunner
import com.intellij.execution.wsl.WSLCommandLineOptions
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.util.SystemInfo
import com.intellij.util.execution.ParametersListUtil
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.attribute.PosixFilePermissions

class RunghcRunConfiguration(
    project: Project?, factory: ConfigurationFactory?, name: String?
) : LocatableConfigurationBase<RunghcRunConfigurationOptions>(project!!, factory!!, name) {

    private companion object {
        val LOG = logger<RunghcRunConfiguration>()
        val WSL_RESPONSE_PATH = Regex("/tmp/intellij-runghc-[A-Za-z0-9]{8}")
    }

    override fun checkConfiguration() {
        super.checkConfiguration()
        if (options.mode == RunghcMode.CabalComponent) {
            cabalConfigurationProblem()?.let { throw RuntimeConfigurationError(it) }
        }
    }

    override fun suggestedName(): String? {
        val script = options.script?.trim()?.takeIf { it.isNotEmpty() }
        return if (script != null) File(script).name else "runghc"
    }

    override fun isGeneratedName(): Boolean {
        val currentName = name
        return currentName == suggestedName() ||
                currentName.isNullOrEmpty() ||
                currentName == "Runghc" ||
                currentName == "runghc" ||
                currentName == "Unnamed"
    }

    public override fun getOptions(): RunghcRunConfigurationOptions {
        return super.getOptions() as RunghcRunConfigurationOptions
    }

    override fun getConfigurationEditor(): SettingsEditor<out RunConfiguration?> {
        return RunghcSettingsEditor(project)
    }

    fun getEffectiveWorkingDirectory(): String {
        options.workingDirectory?.takeIf { it.isNotEmpty() }?.let { return it }
        project.basePath?.let { return it }
        project.guessProjectDir()?.let { return it.path }
        return "."
    }

    fun findRunghcExecutable(): String {
        val workDir = getEffectiveWorkingDirectory()
        val customPath = options.runghcPath?.takeIf { it.isNotBlank() }
            ?: HaskellLspSettings.getInstance().runghcPath.takeIf { it.isNotBlank() }
        return HaskellToolResolver.findRunghc(workDir, customPath) ?: "runghc"
    }

    /**
     * Builds `runghc [interpreterArguments] <script> [programArguments]`.
     * Interpreter arguments (e.g. `-package`, `-i`) precede the script;
     * program arguments follow it and are passed to the program's `main`.
     */
    fun buildCommandLine(): GeneralCommandLine {
        val workDir = getEffectiveWorkingDirectory()
        val wslInfo = WslSupport.detectWsl(workDir)

        val commandLine = GeneralCommandLine()
        if (wslInfo != null) {
            val customPath = options.runghcPath?.takeIf { it.isNotBlank() }
            commandLine.exePath = customPath ?: "runghc"
        } else {
            commandLine.exePath = findRunghcExecutable()
        }

        options.interpreterArguments?.takeIf { it.isNotBlank() }?.let { args ->
            for (arg in ParametersListUtil.parse(args)) {
                commandLine.addParameter(arg)
            }
        }

        val script = options.script?.takeIf { it.isNotBlank() } ?: ""
        val scriptParam = if (wslInfo != null && script.isNotEmpty()) {
            wslInfo.distribution.getWslPath(Paths.get(script)) ?: script
        } else {
            script
        }
        commandLine.addParameter(scriptParam)

        options.programArguments?.takeIf { it.isNotBlank() }?.let { args ->
            for (arg in ParametersListUtil.parse(args)) {
                commandLine.addParameter(arg)
            }
        }

        commandLine.workDirectory = File(workDir)
        applyEnvironment(commandLine, workDir, wslInfo)
        return commandLine
    }

    private fun applyEnvironment(commandLine: GeneralCommandLine, workDir: String, wslInfo: WslSupport.WslPathInfo?) {
        if (wslInfo == null) {
            HaskellToolResolver.loadCleanDirenvEnvironment(workDir)?.let { commandLine.withEnvironment(it) }
        }
        commandLine.withEnvironment(options.envs).withParentEnvironmentType(
            if (options.isPassParentEnvs) GeneralCommandLine.ParentEnvironmentType.CONSOLE
            else GeneralCommandLine.ParentEnvironmentType.NONE
        )
    }

    private fun cabalConfigurationProblem(): String? {
        val target = options.cabalComponent?.trim().orEmpty()
        return when {
            target.isEmpty() -> "Select a Cabal component, for example mypkg:lib:mypkg or mypkg:exe:my-exe."
            target.startsWith("-") || target.startsWith("@") || target.any(Char::isWhitespace) ->
                "Enter one Cabal component selector, without flags."
            options.script.isNullOrBlank() -> "Select a Haskell script to run in the Cabal component."
            SystemInfo.isWindows && WslSupport.parseWslUncPath(getEffectiveWorkingDirectory()) == null ->
                "Cabal component mode on Windows requires a WSL working directory. Use Direct runghc for native Windows."
            else -> null
        }
    }

    private fun startCabalProcess(): ProcessHandler {
        cabalConfigurationProblem()?.let { throw ExecutionException(it) }
        val (workDir, script) = try {
            val directory = Path.of(getEffectiveWorkingDirectory()).toAbsolutePath().normalize()
            directory to directory.resolve(options.script.orEmpty().trim()).normalize()
        } catch (e: InvalidPathException) {
            throw ExecutionException("Invalid working directory or Haskell script path: ${e.message}", e)
        }
        val wslInfo = WslSupport.detectWsl(workDir.toString())
        if (SystemInfo.isWindows && wslInfo == null) {
            throw ExecutionException("Cannot resolve the WSL distribution for '$workDir'. Check that it is installed and available.")
        }
        val scriptPath = if (wslInfo == null) script.toString() else toWslScriptPath(script, wslInfo)
        if (!Files.isDirectory(workDir)) throw ExecutionException("Cabal working directory '$workDir' does not exist.")
        if (!Files.isRegularFile(script)) throw ExecutionException("Haskell script '$script' does not exist or is not a file.")
        val scriptName = script.fileName.toString()
        if (!scriptName.endsWith(".hs") && !scriptName.endsWith(".lhs")) {
            throw ExecutionException("Select a .hs or .lhs file to run in the Cabal component.")
        }

        val executable = if (wslInfo != null) {
            HaskellToolResolver.CABAL_EXECUTABLE_NAME_UNIX
        } else {
            HaskellToolResolver.findCabal(workDir.toString(), HaskellLspSettings.getInstance().cabalPath)
                ?: throw ExecutionException(
                    "Cannot find Cabal for '$workDir'. Install Cabal 3.12 or newer, or configure its path in Settings | Tools | Haskell LSP."
                )
        }

        val responseContents = cabalScriptResponseContents(
            scriptPath,
            scriptName,
            ParametersListUtil.parse(options.interpreterArguments.orEmpty()),
            ParametersListUtil.parse(options.programArguments.orEmpty())
        )
        val (responseFile, responsePath) = try {
            createCabalResponseFile(workDir, wslInfo)
        } catch (e: IOException) {
            throw ExecutionException("Cannot create a temporary response file for the Cabal script: ${e.message}", e)
        }
        var started = false
        try {
            Files.writeString(responseFile, responseContents)
            val commandLine = GeneralCommandLine(
                executable, "repl", options.cabalComponent.orEmpty().trim(),
                "--repl-no-load", "--disable-multi-repl", "--repl-options=@$responsePath"
            ).withWorkDirectory(workDir.toFile())
            applyEnvironment(commandLine, workDir.toString(), wslInfo)
            val handler = ProcessHandlerFactory.getInstance().createColoredProcessHandler(
                if (wslInfo != null) patchForWsl(commandLine, wslInfo, wslInfo.linuxPath) else commandLine
            )
            handler.addProcessListener(object : ProcessAdapter() {
                override fun processTerminated(event: ProcessEvent) = deleteCabalResponseFile(responseFile)
            })
            started = true
            return handler
        } catch (e: IOException) {
            throw ExecutionException("Cannot write the temporary response file for the Cabal script: ${e.message}", e)
        } finally {
            if (!started) deleteCabalResponseFile(responseFile)
        }
    }

    private fun toWslScriptPath(script: Path, wslInfo: WslSupport.WslPathInfo): String {
        val message = "Cannot access Haskell script '$script' from WSL distribution '${wslInfo.distroName}'."
        return try {
            wslInfo.distribution.getWslPath(script) ?: throw ExecutionException(message)
        } catch (e: IllegalArgumentException) {
            throw ExecutionException(message, e)
        }
    }

    private fun createCabalResponseFile(workDir: Path, wslInfo: WslSupport.WslPathInfo?): Pair<Path, String> {
        if (wslInfo == null) {
            val mode = PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"))
            val file = Files.createTempFile(Path.of("/tmp"), "intellij-runghc-", ".rsp", mode)
            return file to file.toString()
        }
        val output = wslInfo.distribution.executeOnWsl(
            listOf("mktemp", "/tmp/intellij-runghc-XXXXXXXX"),
            WSLCommandLineOptions().setExecuteCommandInShell(false),
            10_000,
            null
        )
        val linuxPath = output.stdout.trim()
        if (output.isTimeout || output.isCancelled || output.exitCode != 0 || !WSL_RESPONSE_PATH.matches(linuxPath)) {
            throw ExecutionException(
                "Cannot create a temporary response file in WSL distribution '${wslInfo.distroName}'. " +
                        "Check that mktemp is available and /tmp is writable. ${output.stderr.trim()}"
            )
        }
        return workDir.root.resolve(linuxPath.removePrefix("/")) to linuxPath
    }

    private fun deleteCabalResponseFile(file: Path) {
        try {
            Files.deleteIfExists(file)
        } catch (e: IOException) {
            LOG.warn("Cannot delete temporary Cabal script response file '$file'.", e)
        }
    }

    private fun patchForWsl(
        commandLine: GeneralCommandLine, wslInfo: WslSupport.WslPathInfo, remoteWorkDir: String?
    ): GeneralCommandLine {
        val wslOptions = WSLCommandLineOptions()
        if (remoteWorkDir != null) wslOptions.setRemoteWorkingDirectory(remoteWorkDir)
        return wslInfo.distribution.patchCommandLine(commandLine, project, wslOptions)
    }

    internal fun startScriptProcess(): ProcessHandler {
        val handler = if (options.mode == RunghcMode.CabalComponent) startCabalProcess() else startDirectProcess()
        ProcessTerminatedListener.attach(handler)
        return handler
    }

    private fun startDirectProcess(): ProcessHandler {
        val commandLine = buildCommandLine()
        val workDir = getEffectiveWorkingDirectory()
        val wslInfo = WslSupport.detectWsl(workDir)
        if (wslInfo != null) {
            val wslWorkDir = wslInfo.distribution.getWslPath(Paths.get(workDir))
            return ProcessHandlerFactory.getInstance().createColoredProcessHandler(
                patchForWsl(commandLine, wslInfo, wslWorkDir)
            )
        }
        if (commandLine.exePath == "runghc" && HaskellToolResolver.findRunghc(workDir) == null) {
            throw ExecutionException(
                "Cannot find 'runghc' executable in directory '$workDir'. " +
                        "Please ensure runghc is installed and available in PATH, GHCup, Nix, or Direnv, " +
                        "or configure the runghc executable path in the Run Configuration or Settings | Tools | Haskell LSP."
            )
        }
        return ProcessHandlerFactory.getInstance().createColoredProcessHandler(commandLine)
    }

    override fun getState(
        executor: Executor, environment: ExecutionEnvironment
    ): RunProfileState {
        return object : CommandLineState(environment) {

            @Throws(ExecutionException::class)
            override fun startProcess(): ProcessHandler = startScriptProcess()

            override fun execute(executor: Executor, runner: ProgramRunner<*>): ExecutionResult {
                val processHandler = startProcess()
                val console = createConsole(executor)
                console?.attachToProcess(processHandler)
                val actions = if (console != null) createActions(console, processHandler, executor) else emptyArray()
                return DefaultExecutionResult(console, processHandler, *actions)
            }
        }
    }
}
