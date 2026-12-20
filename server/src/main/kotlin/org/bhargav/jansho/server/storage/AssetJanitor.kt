package org.bhargav.jansho.server.storage

import com.mongodb.client.model.Filters.eq
import com.mongodb.client.model.Filters.or
import org.bhargav.jansho.server.db.MongoApp
import org.bson.Document

/** Deletes replaced S3 objects once no Mongo document still points at them. */
class AssetJanitor(
    mongo: MongoApp,
    private val storage: AssetStorage,
    private val refs: AssetRefs,
) {
    private val db = mongo.db

    fun retire(previous: Iterable<String?>, kept: Iterable<String?>) {
        val keep = keysOf(kept)
        keysOf(previous).filter { it !in keep }.forEach { key ->
            if (!stillUsed(key)) deleteOwned(key)
        }
    }

    private fun keysOf(values: Iterable<String?>): Set<String> =
        values.mapNotNull { raw ->
            raw?.let(refs::toKey)?.trim()?.takeIf { refs.isKey(it) }
        }.toSet()

    private fun stillUsed(key: String): Boolean {
        val matches = listOf(key, refs.toUrl(key)).distinct()
        fun hit(collection: String, vararg fields: String): Boolean =
            matches.any { value ->
                db.getCollection<Document>(collection)
                    .countDocuments(or(fields.map { eq(it, value) })) > 0
            }
        return hit("shops", "imageUrl") ||
            hit("customers", "imageUrl") ||
            hit("partners", "platePhoto", "vehiclePhoto", "profilePhoto", "dlPhoto", "idPhoto") ||
            hit("shop_partners", "profilePhoto", "dlPhoto", "vehiclePhoto", "addressProofPhoto") ||
            hit("master_products", "imageUrl", "thumbnailUrl", "imageUrls", "variants.imageUrls") ||
            hit("products", "imageUrls", "variants.imageUrls") ||
            hit("orders", "pickupPhotos") ||
            hit("borrowers", "photoKey") ||
            hit("issue_reports", "attachments") ||
            hit("engage_campaigns", "imageUrl") ||
            hit("engage_flashes", "imageUrl")
    }

    private fun deleteOwned(key: String) {
        runCatching { storage.delete(key) }
            .onFailure { println("Asset delete failed for $key: ${it.message}") }
        thumbKey(key)?.let { thumb ->
            runCatching { storage.delete(thumb) }
                .onFailure { println("Asset delete failed for $thumb: ${it.message}") }
        }
    }

    companion object {
        fun thumbKey(key: String): String? {
            val trimmed = key.trim()
            if (!trimmed.endsWith(".jpg") || trimmed.endsWith("-thumb.jpg")) return null
            return trimmed.removeSuffix(".jpg") + "-thumb.jpg"
        }
    }
}
