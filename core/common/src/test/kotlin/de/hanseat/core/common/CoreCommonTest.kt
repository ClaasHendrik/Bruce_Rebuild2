package de.hanseat.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

class CoreCommonTest {
    @Test
    fun `module name is set`() {
        assertEquals("core:common", MODULE_NAME)
    }
}
