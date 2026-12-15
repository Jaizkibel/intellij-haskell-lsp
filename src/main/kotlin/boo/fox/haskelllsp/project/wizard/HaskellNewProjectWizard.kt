package boo.fox.haskelllsp.project.wizard

import boo.fox.haskelllsp.Icons
import boo.fox.haskelllsp.project.HaskellLanguageEdition
import boo.fox.haskelllsp.project.HaskellProjectConfig
import boo.fox.haskelllsp.project.HaskellProjectGenerator
import boo.fox.haskelllsp.project.HaskellProjectType
import com.intellij.ide.util.projectWizard.WizardContext
import com.intellij.ide.wizard.AbstractNewProjectWizardStep
import com.intellij.ide.wizard.GeneratorNewProjectWizard
import com.intellij.ide.wizard.NewProjectWizardBaseStep
import com.intellij.ide.wizard.NewProjectWizardChainStep
import com.intellij.ide.wizard.NewProjectWizardStep
import com.intellij.ide.wizard.RootNewProjectWizardStep
import com.intellij.openapi.observable.properties.GraphProperty
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.ui.dsl.builder.Panel
import com.intellij.ui.dsl.builder.bindItem
import com.intellij.ui.dsl.builder.bindSelected
import java.io.File
import javax.swing.Icon

class HaskellNewProjectWizard : GeneratorNewProjectWizard {

    override val id: String = "haskell"

    override val name: String = "Haskell"

    override val icon: Icon = Icons.Haskell

    override val description: String = "Haskell project based on Cabal with optional Nix flake support"

    override val ordinal: Int = 100

    override fun createStep(context: WizardContext): NewProjectWizardStep =
        NewProjectWizardChainStep(RootNewProjectWizardStep(context))
            .nextStep(::NewProjectWizardBaseStep)
            .nextStep(::HaskellProjectWizardStep)
}

class HaskellProjectWizardStep(private val parent: NewProjectWizardBaseStep) :
    AbstractNewProjectWizardStep(parent) {

    val projectTypeProperty: GraphProperty<HaskellProjectType> = propertyGraph.property(HaskellProjectType.EXECUTABLE)
    var projectType: HaskellProjectType by projectTypeProperty

    val languageEditionProperty: GraphProperty<HaskellLanguageEdition> = propertyGraph.property(HaskellLanguageEdition.GHC2021)
    var languageEdition: HaskellLanguageEdition by languageEditionProperty

    val includeTestsProperty: GraphProperty<Boolean> = propertyGraph.property(true)
    var includeTests: Boolean by includeTestsProperty

    val useHpackProperty: GraphProperty<Boolean> = propertyGraph.property(false)
    var useHpack: Boolean by useHpackProperty

    val addNixFlakeProperty: GraphProperty<Boolean> = propertyGraph.property(false)
    var addNixFlake: Boolean by addNixFlakeProperty

    val addDirenvProperty: GraphProperty<Boolean> = propertyGraph.property(true)
    var addDirenv: Boolean by addDirenvProperty

    override fun setupUI(builder: Panel) {
        builder.group("Haskell Settings") {
            row("Project type:") {
                comboBox(listOf(
                    HaskellProjectType.EXECUTABLE,
                    HaskellProjectType.LIBRARY,
                    HaskellProjectType.EXECUTABLE_AND_LIBRARY
                )).bindItem(projectTypeProperty)
            }
            row("Language edition:") {
                comboBox(listOf(
                    HaskellLanguageEdition.GHC2021,
                    HaskellLanguageEdition.GHC2024,
                    HaskellLanguageEdition.HASKELL2010
                )).bindItem(languageEditionProperty)
            }
            row {
                checkBox("Include test suite")
                    .bindSelected(includeTestsProperty)
            }
            row {
                checkBox("Generate package.yaml (hpack)")
                    .bindSelected(useHpackProperty)
            }
            row {
                checkBox("Add Nix flake (flake.nix)")
                    .bindSelected(addNixFlakeProperty)
            }
            indent {
                row {
                    checkBox("Add .envrc for direnv")
                        .bindSelected(addDirenvProperty)
                        .enabledIf(addNixFlakeProperty)
                }
            }
        }
    }

    override fun setupProject(project: Project) {
        val targetDir = File(parent.path, parent.name)
        val config = HaskellProjectConfig(
            name = parent.name,
            projectType = projectType,
            languageEdition = languageEdition,
            includeTests = includeTests,
            useHpack = useHpack,
            addNixFlake = addNixFlake,
            addDirenv = addDirenv
        )
        HaskellProjectGenerator.generateProject(targetDir, config)

      LocalFileSystem.getInstance().refreshAndFindFileByIoFile(targetDir)?.refresh(false, true)
    }
}
