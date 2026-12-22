package boo.fox.haskelllsp.runconfiguration

import com.intellij.execution.configuration.EnvironmentVariablesData
import com.intellij.execution.configurations.LocatableRunConfigurationOptions

enum class TestFramework(val displayName: String) {
    AutoDetect("Auto-detect (Hspec, Tasty, HUnit)"),
    Hspec("Hspec"),
    Tasty("Tasty"),
    TastyAntXml("Tasty + tasty-ant-xml"),
    None("None / Plain Console");

    override fun toString(): String = displayName
}

class CabalRunConfigurationOptions : LocatableRunConfigurationOptions() {
    private val myCommand = string("test").provideDelegate(this, "command")
    private val myTargets = string("").provideDelegate(this, "targets")
    private val myCabalArguments = string("").provideDelegate(this, "cabalArguments")
    private val myTestOptions = string("").provideDelegate(this, "testOptions")
    // property(...) instead of the inline enum(...) helper: the platform's inline
    // bytecode is built with JVM target 25 and cannot be inlined into this
    // module's JVM 17 target. enum() is reified; property(T) is a plain function
    // and xmlb serializes the enum-typed stored property by name.
    private val myTestFramework = property(TestFramework.AutoDetect) { true }.provideDelegate(this, "testFramework")
    private val myWorkingDirectory = string("").provideDelegate(this, "workingDirectory")
    private val myCabalPath = string("").provideDelegate(this, "cabalPath")
    private val myEnvs = map<String, String>().provideDelegate(this, "envs")
    private val myPassParentEnvs = property(true).provideDelegate(this, "passParentEnvs")

    var command: String?
        get() = myCommand.getValue(this)
        set(command) {
            myCommand.setValue(this, command)
        }

    var targets: String?
        get() = myTargets.getValue(this)
        set(targets) {
            myTargets.setValue(this, targets)
        }

    var cabalArguments: String?
        get() = myCabalArguments.getValue(this)
        set(cabalArguments) {
            myCabalArguments.setValue(this, cabalArguments)
        }

    var testOptions: String?
        get() = myTestOptions.getValue(this)
        set(testOptions) {
            myTestOptions.setValue(this, testOptions)
        }

    var testFramework: TestFramework
        get() = myTestFramework.getValue(this)
        set(testFramework) {
            myTestFramework.setValue(this, testFramework)
        }

    var workingDirectory: String?
        get() = myWorkingDirectory.getValue(this)
        set(workingDirectory) {
            myWorkingDirectory.setValue(this, workingDirectory)
        }

    var cabalPath: String?
        get() = myCabalPath.getValue(this)
        set(cabalPath) {
            myCabalPath.setValue(this, cabalPath)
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
