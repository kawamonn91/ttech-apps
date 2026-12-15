package com.ttech.common.data

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 1つの JSON ファイルに一覧を保存する汎用ストア。
 * - 書き込みは `.tmp` に書いてから置き換えるため、途中で終了しても壊れない
 * - 読み込みに失敗したときは元ファイルを `.corrupt-<ts>` に退避し、データの上書き消失を防ぐ
 */
class JsonListFileStore<T>(
    private val file: File,
    private val decode: (String) -> List<T>,
    private val encode: (List<T>) -> String,
    private val normalize: (List<T>) -> List<T> = { it },
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()
    private val _items = MutableStateFlow<List<T>>(emptyList())
    private val _loaded = MutableStateFlow(false)

    val items: StateFlow<List<T>> = _items.asStateFlow()
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    suspend fun load() = withContext(io) {
        mutex.withLock {
            _items.value = normalize(read())
            _loaded.value = true
        }
    }

    private fun read(): List<T> {
        if (!file.exists()) return emptyList()
        return try {
            decode(file.readText())
        } catch (_: Exception) {
            runCatching { file.renameTo(File(file.parentFile, "${file.name}.corrupt-${clock()}")) }
            emptyList()
        }
    }

    private fun write(list: List<T>) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(encode(list))
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    suspend fun update(transform: (List<T>) -> List<T>) = withContext(io) {
        mutex.withLock {
            val next = normalize(transform(_items.value))
            write(next)
            _items.value = next
        }
    }
}
