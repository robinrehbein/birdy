package de.robinrehbein.birdy.platform.purchase

import de.robinrehbein.birdy.meta.Catalog
import de.robinrehbein.birdy.meta.Kind
import de.robinrehbein.birdy.meta.SkinItem

/**
 * Play product id derivation (platform.md §2.1, `billing.js:7-11`). Regenerated from the live
 * [Catalog] on every call so it can never drift from `docs/native/golden/platform-product-ids.json`.
 */
object ProductIds {
    const val REMOVE_ADS = "birdy_remove_ads"
    const val STARTER_PACK = "birdy_starter_pack"

    const val STARTER_PACK_SKIN = "gold"
    const val STARTER_PACK_HAT = "crown"
    const val STARTER_PACK_TRAIL = "goldrain"
    const val STARTER_PACK_COINS = 500

    /**
     * One id per non-rare skin/world with `price > 0`, in catalog declaration order. Rare skins
     * are coin/achievement-only and never sold for real money (`billing.js:8-9`).
     */
    val itemIds: List<String> = listOf(Kind.Skin, Kind.World).flatMap { kind ->
        Catalog.items(kind).filter { it.price > 0 && (it as? SkinItem)?.rare != true }.map { itemId(kind, it.id) }
    }

    val ids: List<String> = itemIds + REMOVE_ADS + STARTER_PACK

    fun isPermanent(id: String): Boolean = id == REMOVE_ADS || id == STARTER_PACK || itemIds.contains(id)

    fun isAdFree(paidProducts: Collection<String>): Boolean =
        REMOVE_ADS in paidProducts || STARTER_PACK in paidProducts

    fun isStarterPackItem(kind: Kind, id: String?): Boolean = when (kind) {
        Kind.Skin -> id == STARTER_PACK_SKIN
        Kind.Hat -> id == STARTER_PACK_HAT
        Kind.Trail -> id == STARTER_PACK_TRAIL
        else -> false
    }

    fun itemId(kind: Kind, id: String): String = "birdy_${kind.id}_$id"
}
