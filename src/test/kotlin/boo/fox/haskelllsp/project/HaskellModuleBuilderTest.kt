package boo.fox.haskelllsp.project

import boo.fox.haskelllsp.Icons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class HaskellModuleBuilderTest {

    @Test
    fun `test module builder metadata`() {
        val builder = HaskellModuleBuilder()
        assertEquals("Haskell", builder.presentableName)
        assertEquals("haskell", builder.builderId)
        assertEquals("Haskell", builder.groupName)
        assertEquals(50, builder.weight)
        assertEquals(Icons.Haskell, builder.nodeIcon)
        assertNotNull(builder.description)
        assertEquals(HaskellModuleType.instance.id, builder.moduleType.id)
    }

    @Test
    fun `test module type metadata`() {
        val moduleType = HaskellModuleType()
        assertEquals("Haskell", moduleType.name)
        assertEquals(Icons.Haskell, moduleType.getNodeIcon(false))
        assertEquals(Icons.Haskell, moduleType.getNodeIcon(true))
        assertNotNull(moduleType.description)
        val createdBuilder = moduleType.createModuleBuilder()
        assertNotNull(createdBuilder)
    }
}
