package boo.fox.haskelllsp.runconfiguration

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
) : RunConfigurationBase<CabalRunConfigurationOptions?>(project!!, factory, name) {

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
        val systemPath = EnvironmentUtil.getValue("PATH")?.split(File.pathSeparator) ?: emptyList()
        val home = System.getProperty("user.home") ?: ""
        val extraPaths = listOf(
            "$home/.ghcup/bin",
            "$home/.cabal/bin",
            "$home/.local/bin",
            "/usr/local/bin"
        )
        val exeName = if (SystemInfo.isWindows) "cabal.exe" else "cabal"
        return (systemPath + extraPaths).firstNotNullOfOrNull { path ->
            Paths.get(path, exeName).toFile().takeIf { it.canExecute() }
        }?.path ?: "cabal"
    }

    fun buildCommandLine(): Pair<GeneralCommandLine, File?> {
        val rawCommand = options.command?.takeIf { it.isNotEmpty() } ?: "test"
        val workDir = getEffectiveWorkingDirectory()
        val wslInfo = WslSupport.detectWsl(workDir)

        val commandLine = GeneralCommandLine()
        if (wslInfo != null) {
            commandLine.exePath = "cabal"
        } else {
            commandLine.exePath = findCabalExecutable()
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
                    wslInfo.distribution.getWslPath(xmlFile.absolutePath) ?: xmlFile.absolutePath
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
                    val wslWorkDir = wslInfo.distribution.getWslPath(workDir)
                    val patchedCommandLine = wslInfo.distribution.patchCommandLine(
                        commandLine,
                        project,
                        wslWorkDir,
                        false
                    )
                    ProcessHandlerFactory.getInstance().createColoredProcessHandler(patchedCommandLine)
                } else {
                    ProcessHandlerFactory.getInstance().createColoredProcessHandler(commandLine)
                }

                ProcessTerminatedListener.attach(processHandler)
                return processHandler
            }

            override fun execute(executor: Executor, runner: ProgramRunner<*>): ExecutionResult {
                val processHandler = startProcess()
                val rawCommand = options.command?.takeIf { it.isNotEmpty() } ?: "test"
                val isTestCommand = rawCommand == "test" || rawCommand == "v2-test"

                val consoleView = if (isTestCommand) {
                    when (options.testFramework) {
                        TestFramework.TastyAntXml -> {
                            val xmlFile = tastyXmlFile
                            if (xmlFile != null) {
                                processHandler.addProcessListener(object : ProcessAdapter() {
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
                            SMTestRunnerConnectionUtil.createAndAttachConsole("Cabal", processHandler, testConsoleProperties)
                        }
                        TestFramework.AutoDetect, TestFramework.Hspec, TestFramework.Tasty -> {
                            val testConsoleProperties = CabalTestConsoleProperties(this@CabalRunConfiguration, executor)
                            SMTestRunnerConnectionUtil.createAndAttachConsole("Cabal", processHandler, testConsoleProperties)
                        }
                        TestFramework.None -> {
                            createConsole(executor).also { console ->
                                console?.attachToProcess(processHandler)
                            }
                        }
                    }
                } else {
                    createConsole(executor).also { console ->
                        console?.attachToProcess(processHandler)
                    }
                }

                return DefaultExecutionResult(consoleView, processHandler)
            }
        }
    }
}

