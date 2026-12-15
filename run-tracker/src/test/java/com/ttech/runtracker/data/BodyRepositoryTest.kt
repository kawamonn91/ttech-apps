package com.ttech.runtracker.data

import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyRepositoryTest {
    @Test
    fun backsUpCorruptJsonInsteadOfOverwriting() {
        val dir = Files.createTempDirectory("body-test").toFile()
        try {
            val file = dir.resolve("weights.json")
            file.writeText("{corrupt json")
            val repo = BodyRepository(file)
            assertEquals(emptyList<Any>(), repo.entries.value)
            val backups = dir.listFiles { _, name -> name.startsWith("weights.json.corrupt-") }
            assertTrue(backups != null && backups.size == 1)
            assertEquals("{corrupt json", backups!![0].readText())
        } finally {
            dir.deleteRecursively()
        }
    }
}
