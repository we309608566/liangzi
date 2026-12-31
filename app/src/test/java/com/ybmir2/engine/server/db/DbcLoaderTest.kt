package com.ybmir2.engine.server.db

import org.junit.Assert.assertFalse
import org.junit.Test
import java.nio.file.Files

class DbcLoaderTest {
    @Test fun missingMonsterDbDoesNotInventEntities() {
        val dir = Files.createTempDirectory("mir2-dbc-test").toFile()
        val loader = DbcLoader()
        assertFalse(loader.load(dir.absolutePath))
        org.junit.Assert.assertTrue(loader.monsterList.isEmpty())
    }
}
