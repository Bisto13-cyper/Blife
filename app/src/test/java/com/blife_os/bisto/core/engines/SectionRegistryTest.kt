package com.blife_os.bisto.core.engines

import com.blife_os.bisto.core.engines.sections.SectionCapability
import com.blife_os.bisto.core.engines.sections.SectionDef
import com.blife_os.bisto.core.engines.sections.SectionRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionRegistryTest {

    private fun def(id: String, route: String = id, main: Boolean = false) = SectionDef(
        id = id, titleEn = id, titleAr = id, iconKey = "list",
        route = route, isMain = main,
        capabilities = if (main) emptySet() else setOf(SectionCapability.BOTTOM_SLOT)
    )

    @Test
    fun `register and look up by id route and capability`() {
        val registry = SectionRegistry()
            .register(def("main", "home", main = true))
            .register(def("notes"))
        assertEquals("main", registry.main()?.id)
        assertEquals("notes", registry.byRoute("notes")?.id)
        assertEquals(listOf("notes"), registry.withCapability(SectionCapability.BOTTOM_SLOT).map { it.id })
        assertNull(registry.byId("missing"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `duplicate id is rejected`() {
        SectionRegistry().register(def("a")).register(def("a", "other"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `duplicate route is rejected`() {
        SectionRegistry().register(def("a", "same")).register(def("b", "same"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `second main is rejected`() {
        SectionRegistry().register(def("m1", "home", main = true))
            .register(def("m2", "home2", main = true))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `main may not be a bottom slot`() {
        SectionRegistry().register(
            def("main", "home", main = true).copy(
                capabilities = setOf(SectionCapability.BOTTOM_SLOT)
            )
        )
    }

    @Test
    fun `open route pattern and kind owner resolve`() {
        val notes = def("notes").copy(
            openRoutePattern = "note/{id}", objectKinds = setOf("note")
        )
        val registry = SectionRegistry().register(notes)
        assertEquals("note/42", notes.openRoute(42))
        assertEquals("notes", registry.ownerOfKind("note")?.id)
        assertTrue(registry.searchable().isEmpty())
    }
}
