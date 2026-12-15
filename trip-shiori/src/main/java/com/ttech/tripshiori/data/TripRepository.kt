package com.ttech.tripshiori.data

import com.ttech.common.data.JsonListFileStore
import com.ttech.tripshiori.domain.Limits
import com.ttech.tripshiori.domain.Trip
import com.ttech.tripshiori.domain.TripJson
import com.ttech.tripshiori.domain.sanitized
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
private data class Library(val version: Int = 1, val trips: List<Trip> = emptyList())

/**
 * しおりの保管庫。すべてのしおりを1つのJSONファイルに保存する(端末の中だけ。通信はしない)。
 */
class TripRepository(
    file: File,
    io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val store = JsonListFileStore(
        file = file,
        decode = { raw -> TripJson.decodeFromString<Library>(raw).trips.map { it.sanitized() } },
        encode = { list -> TripJson.encodeToString(Library(trips = list)) },
        normalize = { list -> list.take(Limits.MAX_TRIPS).sortedByDescending { it.updatedAtMs } },
        io = io,
        clock = clock,
    )

    /** 更新の新しい順 */
    val trips: StateFlow<List<Trip>> = store.items

    /** 保存されたデータを読み終えたか。読み終える前に画面を出すと、空に見えてしまうため */
    val loaded: StateFlow<Boolean> = store.loaded

    suspend fun load() = store.load()

    /** 全体を更新して保存する。更新後は [Trip.updatedAtMs] の新しい順に並べ直す */
    suspend fun update(transform: (List<Trip>) -> List<Trip>) = store.update(transform)

    /** 1つのしおりを更新する(更新日時も新しくする)。存在しなければ何もしない */
    suspend fun updateTrip(id: String, transform: (Trip) -> Trip) = update { list ->
        list.map { if (it.id == id) transform(it).sanitized(clock()) else it }
    }

    suspend fun add(trip: Trip) = update { it + trip.sanitized(clock()) }

    suspend fun delete(id: String) = update { list -> list.filterNot { it.id == id } }

    fun get(id: String): Trip? = trips.value.firstOrNull { it.id == id }
}
