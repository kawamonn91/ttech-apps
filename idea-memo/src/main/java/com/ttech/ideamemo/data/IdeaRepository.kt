package com.ttech.ideamemo.data

import com.ttech.common.data.JsonListFileStore
import com.ttech.ideamemo.domain.Idea
import com.ttech.ideamemo.domain.IdeaJson
import com.ttech.ideamemo.domain.Limits
import com.ttech.ideamemo.domain.sanitized
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
private data class Library(val version: Int = 1, val ideas: List<Idea> = emptyList())

/**
 * アイデアの保管庫。すべてを1つのJSONファイルに保存する(端末の中だけ。通信はしない)。
 */
class IdeaRepository(
    file: File,
    io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val store = JsonListFileStore(
        file = file,
        decode = { raw -> IdeaJson.decodeFromString<Library>(raw).ideas.map { it.sanitized() } },
        encode = { list -> IdeaJson.encodeToString(Library(ideas = list)) },
        normalize = { list -> list.take(Limits.MAX_IDEAS) },
        io = io,
        clock = clock,
    )

    val ideas: StateFlow<List<Idea>> = store.items
    val loaded: StateFlow<Boolean> = store.loaded

    suspend fun load() = store.load()

    suspend fun update(transform: (List<Idea>) -> List<Idea>) = store.update(transform)

    /** 追加または更新(同じ id なら置き換え)。更新日時を新しくし、内容を整える */
    suspend fun upsert(idea: Idea) = update { list ->
        val now = clock()
        val clean = idea.sanitized(now).let { if (it.createdAtMs == 0L) it.copy(createdAtMs = now) else it }
        if (list.any { it.id == clean.id }) list.map { if (it.id == clean.id) clean else it } else list + clean
    }

    suspend fun addAll(ideas: List<Idea>) = update { it + ideas }

    suspend fun delete(id: String) = update { list -> list.filterNot { it.id == id } }

    fun get(id: String): Idea? = ideas.value.firstOrNull { it.id == id }
}
