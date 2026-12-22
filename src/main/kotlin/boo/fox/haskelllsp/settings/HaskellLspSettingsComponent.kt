package boo.fox.haskelllsp.settings

import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.ui.components.JBLabel
import com.intellij.util.ui.FormBuilder
import javax.swing.JPanel

class HaskellLspSettingsComponent {
    private val hlsPathField = TextFieldWithBrowseButton()
    private val cabalPathField = TextFieldWithBrowseButton()
    private val hdbPathField = TextFieldWithBrowseButton()
    private val runghcPathField = TextFieldWithBrowseButton()
    val panel: JPanel

    init {
        hlsPathField.addBrowseFolderListener(
            null,
            FileChooserDescriptorFactory.createSingleFileNoJarsDescriptor()
                .withTitle("Select Haskell Language Server Path")
                .withDescription("Choose the path to haskell-language-server-wrapper")
        )
        
        cabalPathField.addBrowseFolderListener(
            null,
            FileChooserDescriptorFactory.createSingleFileNoJarsDescriptor()
                .withTitle("Select Cabal Executable Path")
                .withDescription("Choose the path to cabal executable")
        )

        hdbPathField.addBrowseFolderListener(
            null,
            FileChooserDescriptorFactory.createSingleFileNoJarsDescriptor()
                .withTitle("Select Haskell Debugger Path")
                .withDescription("Choose the path to hdb executable")
        )

        runghcPathField.addBrowseFolderListener(
            null,
            FileChooserDescriptorFactory.createSingleFileNoJarsDescriptor()
                .withTitle("Select runghc Executable Path")
                .withDescription("Choose the path to runghc executable")
        )

        // Set default placeholder text
        hlsPathField.text = DEFAULT_DISPLAY_TEXT
        cabalPathField.text = DEFAULT_DISPLAY_TEXT
        hdbPathField.text = DEFAULT_DISPLAY_TEXT
        runghcPathField.text = DEFAULT_DISPLAY_TEXT

        setupPlaceholderFocusListener(hlsPathField)
        setupPlaceholderFocusListener(cabalPathField)
        setupPlaceholderFocusListener(hdbPathField)
        setupPlaceholderFocusListener(runghcPathField)

        panel = FormBuilder.createFormBuilder()
            .addLabeledComponent(JBLabel("Haskell Language Server path:"), hlsPathField)
            .addLabeledComponent(JBLabel("Cabal executable path:"), cabalPathField)
            .addLabeledComponent(JBLabel("Haskell Debugger (hdb) path:"), hdbPathField)
            .addLabeledComponent(JBLabel("runghc executable path:"), runghcPathField)
            .addComponentFillVertically(JPanel(), 0)
            .panel
    }

    private fun setupPlaceholderFocusListener(field: TextFieldWithBrowseButton) {
        field.textField.addFocusListener(object : java.awt.event.FocusAdapter() {
            override fun focusGained(e: java.awt.event.FocusEvent?) {
                if (field.text == DEFAULT_DISPLAY_TEXT) {
                    field.text = ""
                }
            }

            override fun focusLost(e: java.awt.event.FocusEvent?) {
                if (field.text.isEmpty()) {
                    field.text = DEFAULT_DISPLAY_TEXT
                }
            }
        })
    }

    fun getHlsPath(): String = 
        if (hlsPathField.text == DEFAULT_DISPLAY_TEXT) "" else hlsPathField.text

    fun setHlsPath(path: String) {
        hlsPathField.text = if (path.isEmpty()) DEFAULT_DISPLAY_TEXT else path
    }

    fun getCabalPath(): String =
        if (cabalPathField.text == DEFAULT_DISPLAY_TEXT) "" else cabalPathField.text

    fun setCabalPath(path: String) {
        cabalPathField.text = if (path.isEmpty()) DEFAULT_DISPLAY_TEXT else path
    }

    fun getHdbPath(): String =
        if (hdbPathField.text == DEFAULT_DISPLAY_TEXT) "" else hdbPathField.text

    fun setHdbPath(path: String) {
        hdbPathField.text = if (path.isEmpty()) DEFAULT_DISPLAY_TEXT else path
    }

    fun getRunghcPath(): String =
        if (runghcPathField.text == DEFAULT_DISPLAY_TEXT) "" else runghcPathField.text

    fun setRunghcPath(path: String) {
        runghcPathField.text = if (path.isEmpty()) DEFAULT_DISPLAY_TEXT else path
    }
    
    companion object {
        private const val DEFAULT_DISPLAY_TEXT = "Default (search in PATH / environment)"
    }
}