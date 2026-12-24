package boo.fox.haskelllsp.runconfiguration

import com.intellij.execution.configuration.EnvironmentVariablesData
import com.intellij.execution.configurations.LocatableRunConfigurationOptions

enum class RunghcMode(private val displayName: String) {
    Direct("Direct runghc"),
    CabalComponent("Cabal component");

    override fun toString(): String = displayName
}

class RunghcRunConfigurationOptions : LocatableRunConfigurationOptions() {
    private val myMode = property(RunghcMode.Direct) { it == RunghcMode.Direct }.provideDelegate(this, "mode")
    private val myCabalComponent = string("").provideDelegate(this, "cabalComponent")
    private val myScript = string("").provideDelegate(this, "script")
    private val myInterpreterArguments = string("").provideDelegate(this, "interpreterArguments")
    private val myProgramArguments = string("").provideDelegate(this, "programArguments")
    private val myWorkingDirectory = string("").provideDelegate(this, "workingDirectory")
    private val myRunghcPath = string("").provideDelegate(this, "runghcPath")
    private val myEnvs = map<String, String>().provideDelegate(this, "envs")
    private val myPassParentEnvs = property(true).provideDelegate(this, "passParentEnvs")

    var mode: RunghcMode
        get() = myMode.getValue(this)
        set(mode) {
            myMode.setValue(this, mode)
        }

    var cabalComponent: String?
        get() = myCabalComponent.getValue(this)
        set(component) {
            myCabalComponent.setValue(this, component)
        }

    var script: String?
        get() = myScript.getValue(this)
        set(script) {
            myScript.setValue(this, script)
        }

    var interpreterArguments: String?
        get() = myInterpreterArguments.getValue(this)
        set(interpreterArguments) {
            myInterpreterArguments.setValue(this, interpreterArguments)
        }

    var programArguments: String?
        get() = myProgramArguments.getValue(this)
        set(programArguments) {
            myProgramArguments.setValue(this, programArguments)
        }

    var workingDirectory: String?
        get() = myWorkingDirectory.getValue(this)
        set(workingDirectory) {
            myWorkingDirectory.setValue(this, workingDirectory)
        }

    var runghcPath: String?
        get() = myRunghcPath.getValue(this)
        set(runghcPath) {
            myRunghcPath.setValue(this, runghcPath)
        }

    var envs: MutableMap<String, String>
        get() = myEnvs.getValue(this)
        set(envs) {
            myEnvs.setValue(this, envs)
        }

    var isPassParentEnvs: Boolean
        get() = myPassParentEnvs.getValue(this)
        set(passParentEnvs) {
            myPassParentEnvs.setValue(this, passParentEnvs)
        }

    var envData: EnvironmentVariablesData
        get() = EnvironmentVariablesData.create(envs, isPassParentEnvs)
        set(value) {
            envs = value.envs.toMutableMap()
            isPassParentEnvs = value.isPassParentEnvs
        }
}
