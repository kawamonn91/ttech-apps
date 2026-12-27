package com.ttech.common.data

import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonListFileStoreTest {
    @Test
    fun loadsUpdatesAndBacksUpCorruptFile() = runTest {
        val dir = Files.createTempDirectory("json-store-test").toFile()
        try {
            val file = dir.resolve("items.json")
            file.writeText("{corrupt")
            val store = JsonListFileStore(
                file = file,
                decode = { raw ->
                    require(raw.startsWith("["))
                    raw.removeSurrounding("[", "]").split(",").filter { it.isNotBlank() }
                },
                encode = { list -> "[${list.joinToString(",")}]" },
                clock = { 12345L },
            )
            store.load()
            assertTrue(store.loaded.value)
            assertEquals(emptyList<String>(), store.items.value)
            val backup = dir.resolve("items.json.corrupt-12345")
            assertTrue(backup.exists())
            assertEquals("{corrupt", backup.readText())

            store.update { it + "a" + "b" }
            assertEquals(listOf("a", "b"), store.items.value)
            assertEquals("[a,b]", file.readText())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun loadsMissingAndExistingFilesCleanly() = runTest {
        val dir = Files.createTempDirectory("json-store-load").toFile()
        try {
            val file = dir.resolve("items.json")
            val store = JsonListFileStore(
                file = file,
                decode = { raw -> raw.removeSurrounding("[", "]").split(",").filter { it.isNotBlank() } },
                encode = { list -> "[${list.joinToString(",")}]" },
            )
            store.load()
            assertTrue(store.loaded.value)
            assertEquals(emptyList<String>(), store.items.value)

            val file2 = dir.resolve("existing.json")
            file2.writeText("[x,y]")
            val store2 = JsonListFileStore(
                file = file2,
                decode = { raw -> raw.removeSurrounding("[", "]").split(",").filter { it.isNotBlank() } },
                encode = { list -> "[${list.joinToString(",")}]" },
            )
            store2.load()
            assertEquals(listOf("x", "y"), store2.items.value)
            // 2 回目の load は最新ファイル内容を再読み込みする
            file2.writeText("[changed]")
            store2.load()
            assertEquals(listOf("changed"), store2.items.value)
        } finally {
            dir.deleteRecursively()
        }
    }
}
