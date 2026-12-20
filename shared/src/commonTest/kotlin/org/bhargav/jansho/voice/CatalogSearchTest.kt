package org.bhargav.jansho.voice

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.bhargav.jansho.domain.model.ProductUnit

class CatalogSearchTest {

    private val catalog = listOf(
        TestVoiceCatalog.product("p1", "Parle-G Biscuit", "", ProductUnit.PACKET, null, "Parle"),
        TestVoiceCatalog.product("p2", "Monaco Biscuit", "", ProductUnit.PACKET, null, "Parle"),
        TestVoiceCatalog.product("p3", "Soyabean Oil", "", ProductUnit.LITRE, null, "Fortune"),
        TestVoiceCatalog.product("p4", "Cheeni", "चीनी", ProductUnit.KG, null),
    )

    @Test
    fun brandNameListsAllItsProducts() {
        val result = ProductFuzzyMatcher.search("parle", catalog)!!
        assertEquals(CatalogMatchKind.BRAND, result.kind)
        assertEquals(setOf("p1", "p2"), result.products.map { it.id }.toSet())
    }

    @Test
    fun brandPlusProductPicksTheProduct() {
        val result = ProductFuzzyMatcher.search("parle g", catalog)!!
        assertEquals(CatalogMatchKind.PRODUCT, result.kind)
        assertEquals("p1", result.products.first().id)
        assertTrue(ProductFuzzyMatcher.isConfident(result.matches))
    }

    @Test
    fun wordOrderAndFillerDoNotMatter() {
        val best = ProductFuzzyMatcher.findBest("oil fortune wala", catalog)
        assertEquals("p3", best?.product?.id)
    }

    @Test
    fun soundAlikeSpellingMatches() {
        assertEquals("p4", ProductFuzzyMatcher.findBest("chini", catalog)?.product?.id)
        assertEquals("p4", ProductFuzzyMatcher.findBest("चीनी", catalog)?.product?.id)
    }
}
