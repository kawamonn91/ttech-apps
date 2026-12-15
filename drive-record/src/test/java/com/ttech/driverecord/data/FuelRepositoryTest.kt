package com.ttech.driverecord.data

import com.ttech.driverecord.domain.FuelEntry
import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FuelRepositoryTest {
    @Test
    fun backsUpCorruptJsonInsteadOfOverwriting() = runTest {
        val dir = Files.createTempDirectory("fuel-test").toFile()
        try {
            val file = dir.resolve("fuel.json")
            file.writeText("{corrupt json")
            val repo = FuelRepository(file)
            repo.refresh()
            assertEquals(emptyList<FuelEntry>(), repo.entries.value)
            val backups = dir.listFiles { _, name -> name.startsWith("fuel.json.corrupt-") }
            assertTrue(backups != null && backups.size == 1)
            assertEquals("{corrupt json", backups!![0].readText())
        } finally {
            dir.deleteRecursively()
        }
    }
}
