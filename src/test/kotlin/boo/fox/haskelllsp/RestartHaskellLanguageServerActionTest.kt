package boo.fox.haskelllsp

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.ActionUiKind
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.DataContext
import com.intellij.openapi.actionSystem.Presentation
import com.intellij.platform.testFramework.junit5.codeInsight.fixture.codeInsightProjectFixture
import com.intellij.testFramework.junit5.TestApplication
import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@TestApplication
class RestartHaskellLanguageServerActionTest {

    private val projectFixture = codeInsightProjectFixture()
    private val project by projectFixture

    @Test
    fun testActionIsRegistered() {
        val action = ActionManager.getInstance().getAction("Haskell.RestartLanguageServer")
        assertNotNull(action)
        assertTrue(action is RestartHaskellLanguageServerAction)
    }

    @Test
    fun testPresentationEnabledWithProject() {
        val action = RestartHaskellLanguageServerAction()
        val presentation = Presentation()
        val event = AnActionEvent.createEvent(
            action,
          { dataId -> if (dataId == CommonDataKeys.PROJECT.name) project else null },
            presentation,
            ActionPlaces.MAIN_MENU,
            ActionUiKind.NONE,
            null
        )

        action.update(event)

        assertTrue(presentation.isEnabledAndVisible)
    }

    @Test
    fun testPresentationDisabledWithoutProject() {
        val action = RestartHaskellLanguageServerAction()
        val presentation = Presentation()
        val event = AnActionEvent.createEvent(
            action,
            DataContext.EMPTY_CONTEXT,
            presentation,
            ActionPlaces.MAIN_MENU,
            ActionUiKind.NONE,
            null
        )

        action.update(event)

        assertFalse(presentation.isEnabled)
    }

    @Test
    fun testActionPerformedWithoutProjectIsNoOp() {
        val action = RestartHaskellLanguageServerAction()
        val event = AnActionEvent.createEvent(
            action,
            DataContext.EMPTY_CONTEXT,
            Presentation(),
            ActionPlaces.MAIN_MENU,
            ActionUiKind.NONE,
            null
        )

        action.actionPerformed(event)
    }
}
