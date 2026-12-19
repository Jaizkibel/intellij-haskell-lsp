package boo.fox.haskelllsp.runconfiguration

import boo.fox.haskelllsp.Icons
import com.intellij.execution.configuration.EnvironmentVariablesComponent
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.options.SettingsEditor
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.ui.RawCommandLineEditor
import com.intellij.ui.TextFieldWithAutoCompletion
import com.intellij.util.ui.FormBuilder
import java.awt.event.FocusAdapter
import java.awt.event.FocusEvent
import javax.swing.DefaultComboBoxModel
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.event.PopupMenuEvent
import javax.swing.event.PopupMenuListener

class CabalSettingsEditor(
    private val project: Project
) : SettingsEditor<CabalRunConfiguration>() {
    private val myPanel: JPanel
    private val commandCompletion = TextFieldWithAutoCompletion.StringsCompletionProvider(
        listOf("test", "run", "build", "bench", "repl", "clean", "v2-test", "v2-run", "v2-build", "v2-bench", "v2-repl"),
        Icons.Cabal
    )
    private val commandTextField = TextFieldWithAutoCompletion(project, commandCompletion, true, "test")
    private val targetsField = ComboBox<String>().apply {
        isEditable = true
        maximumRowCount = 20
    }
    private val cabalArgumentsField = RawCommandLineEditor()
    private val testOptionsField = RawCommandLineEditor()
    private val testFrameworkDropdown = ComboBox(TestFramework.values())
    private val testFrameworkLabel = JLabel("Test framework:")
    private val testOptionsLabel = JLabel("Test options:")
    private val workingDirectoryField = TextFieldWithBrowseButton()
    private val cabalExecutableField = TextFieldWithBrowseButton()
    private val environmentVariablesComponent = EnvironmentVariablesComponent()
    private var currentTargetKind: CabalTargetKind? = null
    private var targetSuggestionsInitialized = false
    private var resettingEditor = false

    private fun isTestCommand(): Boolean = isCabalTestCommand(commandTextField.text)

    private fun updateTestComponentState() {
        val isTest = isTestCommand()
        testFrameworkDropdown.isVisible = isTest
        testFrameworkLabel.isVisible = isTest
        testOptionsField.isVisible = isTest
        testOptionsLabel.isVisible = isTest
    }

    private fun targetsText(): String =
        targetsField.editor.item as? String ?: targetsField.selectedItem as? String ?: ""

    private fun setTargetsText(text: String) {
        targetsField.editor.item = text
    }

    private fun replaceTargetSuggestions(labels: List<String>) {
        val text = targetsText()
        val model = targetsField.model as DefaultComboBoxModel<String>
        model.removeAllElements()
        for (label in labels) {
            model.addElement(label)
        }
        targetsField.selectedIndex = -1
        setTargetsText(text)
    }

    private fun refreshTargetSuggestions(force: Boolean = false) {
        if (resettingEditor) return
        val kind = cabalTargetKindForCommand(commandTextField.text)
        if (!force && targetSuggestionsInitialized && kind == currentTargetKind) return

        currentTargetKind = kind
        targetSuggestionsInitialized = true
        if (kind == null) {
            replaceTargetSuggestions(emptyList())
            return
        }

        val targets = CabalTargetDiscovery.discover(project, workingDirectoryField.text)
        replaceTargetSuggestions(targets.forKind(kind))
    }

    init {
        workingDirectoryField.addBrowseFolderListener(
            project,
            FileChooserDescriptorFactory.createSingleFolderDescriptor()
                .withTitle("Select Working Directory")
                .withDescription("Select the working directory for Cabal execution")
        )

        cabalExecutableField.addBrowseFolderListener(
            project,
            FileChooserDescriptorFactory.createSingleFileNoJarsDescriptor()
                .withTitle("Select Cabal Executable")
                .withDescription("Select custom Cabal executable (leave empty for auto-detect)")
        )

        myPanel = FormBuilder.createFormBuilder()
            .addLabeledComponent("Command:", commandTextField)
            .addLabeledComponent("Targets:", targetsField)
            .addLabeledComponent("Cabal arguments:", cabalArgumentsField)
            .addLabeledComponent(testOptionsLabel, testOptionsField)
            .addLabeledComponent(testFrameworkLabel, testFrameworkDropdown)
            .addLabeledComponent("Working directory:", workingDirectoryField)
            .addLabeledComponent("Cabal executable:", cabalExecutableField)
            .addComponent(environmentVariablesComponent)
            .panel

        targetsField.addPopupMenuListener(object : PopupMenuListener {
            override fun popupMenuWillBecomeVisible(event: PopupMenuEvent) {
                refreshTargetSuggestions(force = true)
            }

            override fun popupMenuWillBecomeInvisible(event: PopupMenuEvent) = Unit
            override fun popupMenuCanceled(event: PopupMenuEvent) = Unit
        })
        workingDirectoryField.textField.addFocusListener(object : FocusAdapter() {
            override fun focusLost(event: FocusEvent) {
                refreshTargetSuggestions(force = true)
            }
        })

        updateTestComponentState()
        commandTextField.addDocumentListener(object : com.intellij.openapi.editor.event.DocumentListener {
            override fun documentChanged(event: com.intellij.openapi.editor.event.DocumentEvent) {
                updateTestComponentState()
                refreshTargetSuggestions()
            }
        })
    }

    override fun resetEditorFrom(cabalRunConfiguration: CabalRunConfiguration) {
        resettingEditor = true
        try {
            val options = cabalRunConfiguration.options
            commandTextField.text = options.command ?: "test"
            setTargetsText(options.targets ?: "")
            cabalArgumentsField.text = options.cabalArguments ?: ""
            testOptionsField.text = options.testOptions ?: ""
            testFrameworkDropdown.selectedItem = options.testFramework
            workingDirectoryField.text = options.workingDirectory ?: ""
            cabalExecutableField.text = options.cabalPath ?: ""
            environmentVariablesComponent.envData = options.envData
            updateTestComponentState()
        } finally {
            resettingEditor = false
        }
        refreshTargetSuggestions(force = true)
    }

    override fun applyEditorTo(cabalRunConfiguration: CabalRunConfiguration) {
        val options = cabalRunConfiguration.options
        if (commandTextField.text.trim().isEmpty()) {
            commandTextField.text = "test"
        }
        options.command = commandTextField.text.trim()
        options.targets = targetsText().trim()
        options.cabalArguments = cabalArgumentsField.text.trim()
        options.testOptions = testOptionsField.text.trim()
        options.testFramework = testFrameworkDropdown.selectedItem as? TestFramework ?: TestFramework.AutoDetect
        options.workingDirectory = workingDirectoryField.text.trim()
        options.cabalPath = cabalExecutableField.text.trim()
        options.envData = environmentVariablesComponent.envData
    }

    override fun createEditor(): JComponent {
        return myPanel
    }
}
