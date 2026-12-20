package org.bhargav.jansho.voice

import org.bhargav.jansho.domain.model.Product
import org.bhargav.jansho.domain.model.ProductCategory
import org.bhargav.jansho.domain.model.ProductUnit

internal object TestVoiceCatalog {
    fun products(): List<Product> = listOf(
        product("p_sugar", "Sugar", "चीनी", ProductUnit.KG, "cheeni,chini,sugar,चीनी"),
        product("p_toor", "Toor Dal", "तूर दाल", ProductUnit.KG, "toor dal,tuar dal,tuar daal,toor daal,तूर दाल"),
        product("p_masala", "Garam Masala 50g", "गरम मसाला 50g", ProductUnit.PACKET, "garam masala,masala,मसाला"),
        product("p_coriander", "Coriander Powder 100g", "धनिया पाउडर 100g", ProductUnit.PACKET, "dhaniya,dhaniya powder,धनिया,धनिया पाउडर"),
    )

    fun product(
        id: String,
        name: String,
        nameHi: String,
        unit: ProductUnit,
        alias: String?,
        brandName: String = "",
    ) = Product(
        id = id,
        shopId = "shop_test",
        name = name,
        nameHi = nameHi,
        category = ProductCategory.GENERAL_GROCERY,
        unit = unit,
        barcode = null,
        sellingPrice = 10.0,
        costPrice = 8.0,
        stockQty = 10.0,
        lowStockThreshold = 1.0,
        voiceAlias = alias,
        brandName = brandName,
    )
}
