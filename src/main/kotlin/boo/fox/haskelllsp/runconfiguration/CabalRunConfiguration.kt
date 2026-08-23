package boo.fox.haskelllsp.runconfiguration

import boo.fox.haskelllsp.settings.HaskellLspSettings
import boo.fox.haskelllsp.util.HaskellToolResolver
import boo.fox.haskelllsp.wsl.WslSupport
import com.intellij.execution.DefaultExecutionResult
import com.intellij.execution.ExecutionException
import com.intellij.execution.ExecutionResult
import com.intellij.execution.Executor
import com.intellij.execution.configurations.*
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.execution.process.*
import com.intellij.execution.runners.ExecutionEnvironment
import com.intellij.execution.runners.ExecutionEnvironmentBuilder
import com.intellij.execution.runners.ProgramRunner
import com.intellij.execution.testframework.sm.SMTestRunnerConnectionUtil
import com.intellij.execution.testframework.sm.runner.history.actions.AbstractImportTestsAction.ImportRunProfile
import com.intellij.execution.wsl.WSLCommandLineOptions
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.util.SystemInfo
import com.intellij.openapi.util.io.FileUtilRt
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.util.EnvironmentUtil
import com.intellij.util.execution.ParametersListUtil
import java.io.File
import java.nio.file.Paths

class CabalRunConfiguration(
    project: Project?, factory: ConfigurationFactory?, name: String?
) : LocatableConfigurationBase<CabalRunConfigurationOptions>(project!!, factory!!, name) {

    override fun suggestedName(): String? {
        val cmd = options.command?.trim()?.takeIf { it.isNotEmpty() } ?: "test"
        val targets = options.targets?.trim()?.takeIf { it.isNotEmpty() }
        val baseCmd = if (cmd.startsWith("cabal ")) cmd else "cabal $cmd"
        return if (targets != null) {
            "$baseCmd $targets"
        } else {
            baseCmd
        }
    }

    override fun isGeneratedName(): Boolean {
        val currentName = name
        return currentName == suggestedName() ||
                currentName.isNullOrEmpty() ||
                currentName == "Cabal" ||
                currentName == "cabal" ||
                currentName == "Unnamed"
    }

    public override fun getOptions(): CabalRunConfigurationOptions {
        return super.getOptions() as CabalRunConfigurationOptions
    }

    override fun getConfigurationEditor(): SettingsEditor<out RunConfiguration?> {
        return CabalSettingsEditor(project)
    }

    fun getEffectiveWorkingDirectory(): String {
        options.workingDirectory?.takeIf { it.isNotEmpty() }?.let { return it }
        project.basePath?.let { return it }
        project.guessProjectDir()?.let { return it.path }
        return "."
    }

    fun findCabalExecutable(): String {
        val workDir = getEffectiveWorkingDirectory()
        val customPath = options.cabalPath?.takeIf { it.isNotBlank() }
            ?: HaskellLspSettings.getInstance().cabalPath.takeIf { it.isNotBlank() }
        return HaskellToolResolver.findCabal(workDir, customPath) ?: "cabal"
    }

    fun buildCommandLine(): Pair<GeneralCommandLine, File?> {
        val rawCommand = options.command?.takeIf { it.isNotEmpty() } ?: "test"
        val workDir = getEffectiveWorkingDirectory()
        val wslInfo = WslSupport.detectWsl(workDir)

        val commandLine = GeneralCommandLine()
        if (wslInfo != null) {
            val customPath = options.cabalPath?.takeIf { it.isNotBlank() }
            commandLine.exePath = customPath ?: "cabal"
        } else {
            commandLine.exePath = findCabalExecutable()
            // Load direnv environment if available for the project directory
            val direnvEnv = HaskellToolResolver.loadCleanDirenvEnvironment(workDir)
            if (!direnvEnv.isNullOrEmpty()) {
                commandLine.withEnvironment(direnvEnv)
            }
        }

        commandLine.addParameter(rawCommand)

        // Add targets if provided
        options.targets?.takeIf { it.isNotBlank() }?.let { targets ->
            for (target in ParametersListUtil.parse(targets)) {
                commandLine.addParameter(target)
            }
        }

        // Add extra cabal arguments
        options.cabalArguments?.takeIf { it.isNotBlank() }?.let { args ->
            for (arg in ParametersListUtil.parse(args)) {
                commandLine.addParameter(arg)
            }
        }

        var tastyAntXmlFile: File? = null
        val isTestCommand = rawCommand == "test" || rawCommand == "v2-test"
        if (isTestCommand) {
            commandLine.addParameter("--test-show-details=always")

            if (options.testFramework == TestFramework.TastyAntXml) {
                val xmlFile = FileUtilRt.createTempFile("cabal-test-", ".xml", true)
                tastyAntXmlFile = xmlFile
                val xmlPath = if (wslInfo != null) {
                    wslInfo.distribution.getWslPath(Paths.get(xmlFile.absolutePath)) ?: xmlFile.absolutePath
                } else {
                    xmlFile.absolutePath
                }
                commandLine.addParameter("--test-option=--xml=$xmlPath")
            }

            options.testOptions?.takeIf { it.isNotBlank() }?.let { testOpts ->
                for (opt in ParametersListUtil.parse(testOpts)) {
                    commandLine.addParameter("--test-option=$opt")
                }
            }
        }

        commandLine.workDirectory = File(workDir)
        commandLine.withEnvironment(options.envs)
        commandLine.withParentEnvironmentType(
            if (options.isPassParentEnvs) GeneralCommandLine.ParentEnvironmentType.CONSOLE
            else GeneralCommandLine.ParentEnvironmentType.NONE
        )

        return Pair(commandLine, tastyAntXmlFile)
    }

    override fun getState(
        executor: Executor, environment: ExecutionEnvironment
    ): RunProfileState {
        return object : CommandLineState(environment) {
            private var tastyXmlFile: File? = null

            @Throws(ExecutionException::class)
            override fun startProcess(): ProcessHandler {
                val (commandLine, xmlFile) = buildCommandLine()
                tastyXmlFile = xmlFile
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
                    if (!exeFile.isAbsolute && commandLine.exePath == "cabal") {
                        val isCabalFound = HaskellToolResolver.findCabal(workDir) != null
                        if (!isCabalFound) {
                            throw ExecutionException(
                                "Cannot find 'cabal' executable in directory '$workDir'. " +
                                "Please ensure Cabal is installed and available in PATH, GHCup, Nix, or Direnv, " +
                                "or configure the Cabal executable path in the Run Configuration or Settings | Tools | Haskell LSP."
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
                val rawCommand = options.command?.takeIf { it.isNotEmpty() } ?: "test"
                val isTestCommand = rawCommand == "test" || rawCommand == "v2-test"

                return if (isTestCommand) {
                    when (options.testFramework) {
                        TestFramework.TastyAntXml -> {
                            val xmlFile = tastyXmlFile
                            if (xmlFile != null) {
                                processHandler.addProcessListener(object : ProcessListener {
                                    override fun processTerminated(event: ProcessEvent) {
                                        if (xmlFile.exists()) {
                                            val vFile = LocalFileSystem.getInstance().refreshAndFindFileByIoFile(xmlFile)
                                            if (vFile != null) {
                                                val profile = ImportRunProfile(vFile, project, executor)
                                                val defaultExecutor = DefaultRunExecutor.getRunExecutorInstance()
                                                val builder = ExecutionEnvironmentBuilder.create(project, defaultExecutor, profile)
                                                builder.executor(executor)
                                                builder.target(profile.target)
                                                builder.buildAndExecute()
                                            }
                                        }
                                    }
                                })
                            }
                            val testConsoleProperties = CabalTestConsoleProperties(this@CabalRunConfiguration, executor)
                            val console = SMTestRunnerConnectionUtil.createAndAttachConsole("Cabal", processHandler, testConsoleProperties)
                            val actions = createActions(console, processHandler, executor)
                            DefaultExecutionResult(console, processHandler, *actions)
                        }
                        TestFramework.AutoDetect, TestFramework.Hspec, TestFramework.Tasty -> {
                            val testConsoleProperties = CabalTestConsoleProperties(this@CabalRunConfiguration, executor)
                            val console = SMTestRunnerConnectionUtil.createAndAttachConsole("Cabal", processHandler, testConsoleProperties)
                            val actions = createActions(console, processHandler, executor)
                            DefaultExecutionResult(console, processHandler, *actions)
                        }
                        TestFramework.None -> {
                            val console = createConsole(executor)
                            console?.attachToProcess(processHandler)
                            val actions = if (console != null) createActions(console, processHandler, executor) else emptyArray()
                            DefaultExecutionResult(console, processHandler, *actions)
                        }
                    }
                } else {
                    val console = createConsole(executor)
                    console?.attachToProcess(processHandler)
                    val actions = if (console != null) createActions(console, processHandler, executor) else emptyArray()
                    DefaultExecutionResult(console, processHandler, *actions)
                }
            }
        }
    }
}

