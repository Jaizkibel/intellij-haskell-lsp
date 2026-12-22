package boo.fox.haskelllsp.project

import com.intellij.ide.util.projectWizard.ModuleWizardStep
import com.intellij.ide.util.projectWizard.WizardContext
import com.intellij.openapi.ui.ComboBox
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.dsl.builder.panel
import javax.swing.JComponent

class HaskellModuleWizardStep(
    private val builder: HaskellModuleBuilder,
    private val context: WizardContext
) : ModuleWizardStep() {

    private val projectTypeCombo = ComboBox(HaskellProjectType.entries.toTypedArray())
    private val languageEditionCombo = ComboBox(HaskellLanguageEdition.entries.toTypedArray())
    private val includeTestsCheckBox = JBCheckBox("Include test suite", true)
    private val useHpackCheckBox = JBCheckBox("Generate package.yaml (hpack)", false)
    private val addNixFlakeCheckBox = JBCheckBox("Add Nix flake (flake.nix)", false)
    private val addDirenvCheckBox = JBCheckBox("Add .envrc for direnv", true)

    init {
        addNixFlakeCheckBox.addActionListener {
            addDirenvCheckBox.isEnabled = addNixFlakeCheckBox.isSelected
        }
        addDirenvCheckBox.isEnabled = addNixFlakeCheckBox.isSelected
    }

    override fun getComponent(): JComponent {
        return panel {
            group("Haskell Settings") {
                row("Project type:") {
                    cell(projectTypeCombo)
                }
                row("Language edition:") {
                    cell(languageEditionCombo)
                }
                row {
                    cell(includeTestsCheckBox)
                }
                row {
                    cell(useHpackCheckBox)
                }
                row {
                    cell(addNixFlakeCheckBox)
                }
                indent {
                    row {
                        cell(addDirenvCheckBox)
                    }
                }
            }
        }
    }

    override fun updateDataModel() {
        val projectName = builder.name ?: context.projectName ?: "my-haskell-project"
        builder.projectConfig = HaskellProjectConfig(
            name = projectName,
            projectType = projectTypeCombo.selectedItem as? HaskellProjectType ?: HaskellProjectType.EXECUTABLE,
            languageEdition = languageEditionCombo.selectedItem as? HaskellLanguageEdition ?: HaskellLanguageEdition.GHC2021,
            includeTests = includeTestsCheckBox.isSelected,
            useHpack = useHpackCheckBox.isSelected,
            addNixFlake = addNixFlakeCheckBox.isSelected,
            addDirenv = addDirenvCheckBox.isSelected
        )
    }
}
