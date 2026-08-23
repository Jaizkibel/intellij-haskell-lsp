package boo.fox.haskelllsp.project

import boo.fox.haskelllsp.Icons
import boo.fox.haskelllsp.project.wizard.HaskellNewProjectWizard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class HaskellNewProjectWizardTest {

    @Test
    fun `test new project wizard properties`() {
        val wizard = HaskellNewProjectWizard()
        assertEquals("haskell", wizard.id)
        assertEquals("Haskell", wizard.name)
        assertEquals(Icons.Haskell, wizard.icon)
        assertEquals(100, wizard.ordinal)
        assertNotNull(wizard.description)
    }
}
