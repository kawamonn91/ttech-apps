package com.ttech.travelwishlist.data

import com.ttech.common.data.JsonListFileStore
import com.ttech.travelwishlist.domain.Limits
import com.ttech.travelwishlist.domain.Place
import com.ttech.travelwishlist.domain.WishJson
import com.ttech.travelwishlist.domain.sanitized
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
private data class Library(val version: Int = 1, val places: List<Place> = emptyList())

/**
 * 行きたい場所の保管庫。すべてを1つのJSONファイルに保存する(端末の中だけ。通信はしない)。
 */
class WishRepository(
    file: File,
    io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val store = JsonListFileStore(
        file = file,
        decode = { raw -> WishJson.decodeFromString<Library>(raw).places.map { it.sanitized() } },
        encode = { list -> WishJson.encodeToString(Library(places = list)) },
        normalize = { list -> list.take(Limits.MAX_PLACES) },
        io = io,
        clock = clock,
    )

    val places: StateFlow<List<Place>> = store.items
    val loaded: StateFlow<Boolean> = store.loaded

    suspend fun load() = store.load()

    suspend fun update(transform: (List<Place>) -> List<Place>) = store.update(transform)

    /** 追加または更新(同じ id なら置き換え)。更新日時を新しくし、内容を整える */
    suspend fun upsert(place: Place) = update { list ->
        val now = clock()
        val clean = place.sanitized(now).let { if (it.createdAtMs == 0L) it.copy(createdAtMs = now) else it }
        if (list.any { it.id == clean.id }) list.map { if (it.id == clean.id) clean else it } else list + clean
    }

    suspend fun addAll(places: List<Place>) = update { it + places }

    suspend fun delete(id: String) = update { list -> list.filterNot { it.id == id } }

    fun get(id: String): Place? = places.value.firstOrNull { it.id == id }
}
