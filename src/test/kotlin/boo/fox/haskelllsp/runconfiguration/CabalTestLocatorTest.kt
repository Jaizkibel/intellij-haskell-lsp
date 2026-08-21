package boo.fox.haskelllsp.runconfiguration

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class CabalTestLocatorTest : BasePlatformTestCase() {

    fun testCoordinateParsing() {
        val coord1 = CabalTestLocator.parseFilePathWithCoordinates("test/Spec.hs:24:5")
        assertEquals("test/Spec.hs", coord1.filePath)
        assertEquals(24, coord1.line)
        assertEquals(5, coord1.column)

        val coord2 = CabalTestLocator.parseFilePathWithCoordinates("MathSpec.hs:10")
        assertEquals("MathSpec.hs", coord2.filePath)
        assertEquals(10, coord2.line)
        assertEquals(-1, coord2.column)

        val coord3 = CabalTestLocator.parseFilePathWithCoordinates("/absolute/path/test.hs")
        assertEquals("/absolute/path/test.hs", coord3.filePath)
        assertEquals(-1, coord3.line)
        assertEquals(-1, coord3.column)
    }

    fun testGetLocationForCreatedFile() {
        val psiFile = myFixture.addFileToProject("test/MathSpec.hs", "module MathSpec where\n\n-- Line 3\nspec = undefined")
        val locator = CabalTestLocator()
        val locations = locator.getLocation(
            "file",
            "test/MathSpec.hs:3:1",
            project,
            GlobalSearchScope.projectScope(project)
        )

        assertEquals(1, locations.size)
        val location = locations.first()
        assertNotNull(location.psiElement)
        assertEquals(psiFile.virtualFile, location.psiElement.containingFile.virtualFile)
    }
}
