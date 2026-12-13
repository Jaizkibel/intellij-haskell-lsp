package boo.fox.haskelllsp.debug

import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.ui.RawCommandLineEditor
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBTextField
import com.intellij.util.execution.ParametersListUtil
import com.intellij.util.ui.FormBuilder
import com.redhat.devtools.lsp4ij.dap.configurations.DAPRunConfiguration
import javax.swing.JComponent
import javax.swing.JPanel

/**
 * Haskell-specific editor for the generic LSP4IJ DAP run configuration when the
 * "Haskell Debugger" server is selected. It edits the same underlying state as
 * the generic editor (`file`, `workingDirectory`, launch-configuration JSON),
 * but hides the raw JSON behind language-appropriate fields.
 */
class HaskellDebugSettingsEditor(
    project: Project
) : SettingsEditor<DAPRunConfiguration>() {

    private val fileField = TextFieldWithBrowseButton()
    private val workingDirectoryField = TextFieldWithBrowseButton()
    private val entryPointField = JBTextField(HaskellDebugLaunchParameters.DEFAULT_ENTRY_POINT)
    private val entryArgsField = RawCommandLineEditor()
    private val extraGhcArgsField = RawCommandLineEditor()

    private val panel: JPanel

    init {
        fileField.addBrowseFolderListener(
            project,
            FileChooserDescriptorFactory.createSingleFileNoJarsDescriptor()
                .withTitle("Select Haskell Entry File")
                .withDescription("Select the Haskell file containing the entry point (usually its main function)")
                .withFileFilter { it.extension == "hs" || it.extension == "lhs" }
        )

        workingDirectoryField.addBrowseFolderListener(
            project,
            FileChooserDescriptorFactory.createSingleFolderDescriptor()
                .withTitle("Select Working Directory")
                .withDescription("Project root passed to hdb (empty = project directory)")
        )

        panel = FormBuilder.createFormBuilder()
            .addLabeledComponent(JBLabel("Entry file:"), fileField)
            .addLabeledComponent(JBLabel("Working directory (project root):"), workingDirectoryField)
            .addLabeledComponent(JBLabel("Entry point:"), entryPointField)
            .addLabeledComponent(JBLabel("Entry arguments:"), entryArgsField)
            .addLabeledComponent(JBLabel("Extra GHC arguments:"), extraGhcArgsField)
            .addComponent(JBLabel("Requires hdb (haskell-debugger) with GHC 9.14+; configure its path in Settings | Tools | Haskell LSP."))
            .panel
    }

    override fun resetEditorFrom(config: DAPRunConfiguration) {
        fileField.text = config.file ?: ""
        workingDirectoryField.text = config.workingDirectory ?: ""
        val parsed = HaskellDebugLaunchParameters.parseLaunchJson(config.launchConfiguration)
        entryPointField.text = parsed.entryPoint
        entryArgsField.text = ParametersListUtil.join(parsed.entryArgs)
        extraGhcArgsField.text = ParametersListUtil.join(parsed.extraGhcArgs)
    }

    override fun applyEditorTo(config: DAPRunConfiguration) {
        config.file = fileField.text.trim()
        config.workingDirectory = workingDirectoryField.text.trim()
        config.launchConfiguration = HaskellDebugLaunchParameters.buildLaunchJson(
            entryPoint = entryPointField.text.trim().ifBlank { HaskellDebugLaunchParameters.DEFAULT_ENTRY_POINT },
            entryArgs = ParametersListUtil.parse(entryArgsField.text),
            extraGhcArgs = ParametersListUtil.parse(extraGhcArgsField.text)
        )
    }

    override fun createEditor(): JComponent = panel
}
