package uz.itcode.ogoh.core.database

/** The server's pack list as last seen (in `sync_state`), for the packs screen without network. */
class RegionCatalogStore(private val db: OgohDatabase) {
    suspend fun load(): String? = db.syncState().get(KEY)

    suspend fun save(text: String) = db.syncState().put(SyncStateEntity(KEY, text))

    private companion object {
        const val KEY = "regions"
    }
}
