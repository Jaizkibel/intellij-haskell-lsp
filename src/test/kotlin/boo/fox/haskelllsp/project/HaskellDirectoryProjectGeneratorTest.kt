package boo.fox.haskelllsp.project

import boo.fox.haskelllsp.Icons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class HaskellDirectoryProjectGeneratorTest {

    @Test
    fun `test directory project generator metadata`() {
        val generator = HaskellDirectoryProjectGenerator()
        assertEquals("Haskell", generator.name)
        assertEquals(Icons.Haskell, generator.logo)
        assertNotNull(generator.description)
    }
}
