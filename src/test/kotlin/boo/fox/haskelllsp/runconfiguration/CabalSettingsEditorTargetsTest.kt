package boo.fox.haskelllsp.runconfiguration

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.util.Disposer
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.awt.Component
import java.awt.Container
import java.nio.file.Files
import java.nio.file.Path
import javax.swing.DefaultComboBoxModel
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@TestApplication
class CabalSettingsEditorTargetsTest {
    private val projectFixture = codeInsightProjectFixture()
    private val project by projectFixture

    @TempDir
    lateinit var tempDir: Path

    @Test
    fun populatesSuggestionsForCommandWithoutReplacingTypedTargets() {
        Files.writeString(
            tempDir.resolve("demo.cabal"),
            """
            name: demo
            executable demo-exe
            test-suite demo-spec
            """.trimIndent()
        )

        val factory = CabalRunConfigurationType().configurationFactories[0]
        val configuration = factory.createTemplateConfiguration(project) as CabalRunConfiguration
        configuration.options.command = "run"
        configuration.options.targets = "custom-target --flag"
        configuration.options.workingDirectory = tempDir.toString()

        ApplicationManager.getApplication().invokeAndWait {
            val editor = CabalSettingsEditor(project)
            resetEditor(editor, configuration)
            val combobox = findEditableComboBox(createEditor(editor))
            assertNotNull(combobox)
            val model = combobox.model as DefaultComboBoxModel<*>

            assertEquals(listOf("demo-exe"), model.items().toList())
            assertEquals("custom-target --flag", combobox.editor.item)
            applyEditor(editor, configuration)
            assertEquals("custom-target --flag", configuration.options.targets)

            configuration.options.command = "test"
            resetEditor(editor, configuration)
            assertEquals(listOf("demo-spec"), model.items().toList())
            assertEquals("custom-target --flag", combobox.editor.item)

            combobox.selectedItem = "demo-spec"
            assertEquals("demo-spec", combobox.editor.item)
            applyEditor(editor, configuration)
            assertEquals("demo-spec", configuration.options.targets)
            assertTrue(configuration.options.command == "test")
            Disposer.dispose(editor)
        }
    }

    @Test
    fun runghcOffersQualifiedComponentsAndPreservesTypedSelectors() {
        Files.writeString(
            tempDir.resolve("demo.cabal"),
            """
            name: demo
            library
            library shared
            executable shared
            test-suite demo-spec
            benchmark speed
            foreign-library native
            """.trimIndent()
        )
        val factory = RunghcRunConfigurationType().configurationFactories[0]
        val configuration = factory.createTemplateConfiguration(project) as RunghcRunConfiguration
        configuration.options.mode = RunghcMode.CabalComponent
        configuration.options.cabalComponent = "demo:lib:custom"
        configuration.options.workingDirectory = tempDir.toString()

        ApplicationManager.getApplication().invokeAndWait {
            val editor = RunghcSettingsEditor(project)
            try {
                editor.resetFrom(configuration)
                val combo = assertNotNull(findEditableComboBox(editor.component))
                assertTrue(combo.isVisible)
                assertEquals(
                    listOf(
                        "demo:bench:speed", "demo:exe:shared", "demo:flib:native",
                        "demo:lib:demo", "demo:lib:shared", "demo:test:demo-spec"
                    ),
                    (0 until combo.itemCount).map(combo::getItemAt)
                )
                assertEquals("demo:lib:custom", combo.editor.item)

                combo.editor.item = "unapplied"
                editor.resetFrom(configuration)
                assertEquals("demo:lib:custom", combo.editor.item)

                combo.editor.item = "demo:exe:typed"
                editor.applyTo(configuration)
                assertEquals("demo:exe:typed", configuration.options.cabalComponent)

                combo.selectedItem = "demo:bench:speed"
                editor.applyTo(configuration)
                assertEquals("demo:bench:speed", configuration.options.cabalComponent)
            } finally {
                Disposer.dispose(editor)
            }
        }
    }

    private fun resetEditor(editor: CabalSettingsEditor, configuration: CabalRunConfiguration) {
        invokeProtected(editor, "resetEditorFrom", configuration)
    }

    private fun applyEditor(editor: CabalSettingsEditor, configuration: CabalRunConfiguration) {
        invokeProtected(editor, "applyEditorTo", configuration)
    }

    private fun createEditor(editor: CabalSettingsEditor): Component {
        val method = CabalSettingsEditor::class.java.getDeclaredMethod("createEditor")
        method.isAccessible = true
        return method.invoke(editor) as Component
    }

    private fun invokeProtected(editor: CabalSettingsEditor, methodName: String, configuration: CabalRunConfiguration) {
        val method = CabalSettingsEditor::class.java.getDeclaredMethod(
            methodName,
            CabalRunConfiguration::class.java
        )
        method.isAccessible = true
        method.invoke(editor, configuration)
    }

    private fun DefaultComboBoxModel<*>.items(): List<String> =
        (0 until size).map { getElementAt(it).toString() }

    private fun findEditableComboBox(component: Component): ComboBox<*>? {
        if (component is ComboBox<*> && component.isEditable) return component
        if (component is Container) {
            for (child in component.components) {
                findEditableComboBox(child)?.let { return it }
            }
        }
        return null
    }
}
