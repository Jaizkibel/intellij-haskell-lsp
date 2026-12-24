package boo.fox.haskelllsp.runconfiguration

import com.intellij.execution.configuration.EnvironmentVariablesComponent
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.ui.RawCommandLineEditor
import com.intellij.util.ui.FormBuilder
import java.awt.event.FocusAdapter
import java.awt.event.FocusEvent
import javax.swing.DefaultComboBoxModel
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.event.PopupMenuEvent
import javax.swing.event.PopupMenuListener

class RunghcSettingsEditor(
    private val project: Project
) : SettingsEditor<RunghcRunConfiguration>() {
    private val myPanel: JPanel
    private val modeField = ComboBox(RunghcMode.entries.toTypedArray())
    private val cabalComponentLabel = JLabel("Cabal component:")
    private val cabalComponentField = ComboBox<String>().apply {
        isEditable = true
        maximumRowCount = 20
        toolTipText = "Select a component or enter a selector such as mypkg:lib:mypkg"
    }
    private val scriptField = TextFieldWithBrowseButton()
    private val interpreterArgumentsLabel = JLabel()
    private val interpreterArgumentsField = RawCommandLineEditor()
    private val programArgumentsField = RawCommandLineEditor()
    private val workingDirectoryField = TextFieldWithBrowseButton()
    private val runghcExecutableLabel = JLabel("runghc executable:")
    private val runghcExecutableField = TextFieldWithBrowseButton()
    private val environmentVariablesComponent = EnvironmentVariablesComponent()

    init {
        scriptField.addBrowseFolderListener(
            project,
            FileChooserDescriptorFactory.createSingleFileDescriptor()
                .withExtensionFilter("Haskell files", "hs", "lhs")
                .withTitle("Select Haskell Script")
                .withDescription("Select the Haskell file to run")
        )

        workingDirectoryField.addBrowseFolderListener(
            project,
            FileChooserDescriptorFactory.createSingleFolderDescriptor()
                .withTitle("Select Working Directory")
                .withDescription("Select the directory from which to launch runghc or Cabal")
        )

        runghcExecutableField.addBrowseFolderListener(
            project,
            FileChooserDescriptorFactory.createSingleFileNoJarsDescriptor()
                .withTitle("Select runghc Executable")
                .withDescription("Select custom runghc executable (leave empty for auto-detect)")
        )

        myPanel = FormBuilder.createFormBuilder()
            .addLabeledComponent("Mode:", modeField)
            .addLabeledComponent(cabalComponentLabel, cabalComponentField)
            .addLabeledComponent("Script:", scriptField)
            .addLabeledComponent(interpreterArgumentsLabel, interpreterArgumentsField)
            .addLabeledComponent("Program arguments:", programArgumentsField)
            .addLabeledComponent("Working directory:", workingDirectoryField)
            .addLabeledComponent(runghcExecutableLabel, runghcExecutableField)
            .addComponent(environmentVariablesComponent)
            .panel

        modeField.addActionListener {
            updateModeFields()
            refreshCabalComponents()
        }
        cabalComponentField.addPopupMenuListener(object : PopupMenuListener {
            override fun popupMenuWillBecomeVisible(event: PopupMenuEvent) = refreshCabalComponents()

            override fun popupMenuWillBecomeInvisible(event: PopupMenuEvent) = Unit
            override fun popupMenuCanceled(event: PopupMenuEvent) = Unit
        })
        workingDirectoryField.textField.addFocusListener(object : FocusAdapter() {
            override fun focusLost(event: FocusEvent) = refreshCabalComponents()
        })
        updateModeFields()
    }

    private fun cabalComponentText(): String = cabalComponentField.editor.item as? String ?: ""

    private fun refreshCabalComponents() {
        if (modeField.item != RunghcMode.CabalComponent) return
        val selection = cabalComponentText()
        val components = CabalTargetDiscovery.discover(project, workingDirectoryField.text).components
        cabalComponentField.model = DefaultComboBoxModel(components.toTypedArray()).apply {
            selectedItem = selection
        }
    }

    private fun updateModeFields() {
        val cabal = modeField.selectedItem == RunghcMode.CabalComponent
        cabalComponentLabel.isVisible = cabal
        cabalComponentField.isVisible = cabal
        interpreterArgumentsLabel.text = if (cabal) "GHCi arguments:" else "Interpreter arguments:"
        runghcExecutableLabel.isVisible = !cabal
        runghcExecutableField.isVisible = !cabal
    }

    override fun resetEditorFrom(configuration: RunghcRunConfiguration) {
        val options = configuration.options
        cabalComponentField.editor.item = options.cabalComponent.orEmpty()
        scriptField.text = options.script ?: ""
        interpreterArgumentsField.text = options.interpreterArguments ?: ""
        programArgumentsField.text = options.programArguments ?: ""
        workingDirectoryField.text = options.workingDirectory ?: ""
        runghcExecutableField.text = options.runghcPath ?: ""
        environmentVariablesComponent.envData = options.envData
        modeField.selectedItem = options.mode
    }

    override fun applyEditorTo(configuration: RunghcRunConfiguration) {
        val options = configuration.options
        options.mode = modeField.item
        options.cabalComponent = cabalComponentText().trim()
        options.script = scriptField.text.trim()
        options.interpreterArguments = interpreterArgumentsField.text.trim()
        options.programArguments = programArgumentsField.text.trim()
        options.workingDirectory = workingDirectoryField.text.trim()
        options.runghcPath = runghcExecutableField.text.trim()
        options.envData = environmentVariablesComponent.envData
    }

    override fun createEditor(): JComponent {
        return myPanel
    }
}
