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
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.util.execution.ParametersListUtil
import java.io.File
import java.nio.file.Paths

class RunghcRunConfiguration(
    project: Project?, factory: ConfigurationFactory?, name: String?
) : LocatableConfigurationBase<RunghcRunConfigurationOptions>(project!!, factory!!, name) {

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
            // Load direnv environment if available for the project directory
            val direnvEnv = HaskellToolResolver.loadCleanDirenvEnvironment(workDir)
            if (!direnvEnv.isNullOrEmpty()) {
                commandLine.withEnvironment(direnvEnv)
            }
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
        commandLine.withEnvironment(options.envs)
        commandLine.withParentEnvironmentType(
            if (options.isPassParentEnvs) GeneralCommandLine.ParentEnvironmentType.CONSOLE
            else GeneralCommandLine.ParentEnvironmentType.NONE
        )

        return commandLine
    }

    override fun getState(
        executor: Executor, environment: ExecutionEnvironment
    ): RunProfileState {
        return object : CommandLineState(environment) {

            @Throws(ExecutionException::class)
            override fun startProcess(): ProcessHandler {
                val commandLine = buildCommandLine()
                val workDir = getEffectiveWorkingDirectory()
                val wslInfo = WslSupport.detectWsl(workDir)

                val processHandler = if (wslInfo != null) {
                    val wslWorkDir = wslInfo.distribution.getWslPath(Paths.get(workDir))
                    val wslOptions = WSLCommandLineOptions()
                    if (wslWorkDir != null) {
                        wslOptions.setRemoteWorkingDirectory(wslWorkDir)
                    }
                    val patchedCommandLine = wslInfo.distribution.patchCommandLine(
                        commandLine,
                        project,
                        wslOptions
                    )
                    ProcessHandlerFactory.getInstance().createColoredProcessHandler(patchedCommandLine)
                } else {
                    val exeFile = File(commandLine.exePath)
                    if (!exeFile.isAbsolute && commandLine.exePath == "runghc") {
                        val isRunghcFound = HaskellToolResolver.findRunghc(workDir) != null
                        if (!isRunghcFound) {
                            throw ExecutionException(
                                "Cannot find 'runghc' executable in directory '$workDir'. " +
                                "Please ensure runghc is installed and available in PATH, GHCup, Nix, or Direnv, " +
                                "or configure the runghc executable path in the Run Configuration or Settings | Tools | Haskell LSP."
                            )
                        }
                    }
                    ProcessHandlerFactory.getInstance().createColoredProcessHandler(commandLine)
                }

                ProcessTerminatedListener.attach(processHandler)
                return processHandler
            }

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
