package com.everlogue.app.di

import everlogue.contracts.ErrorCode
import everlogue.contracts.Outcome
import everlogue.contracts.ScenePack
import everlogue.contracts.ScenePackRepository
import everlogue.trip.FixtureScenePackRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionedScenePackRepositoryTest {
    @Test
    fun mergedCatalogLoadsRealV1V2AndV3WithoutSubstitution() = runBlocking {
        val repositories = (1..3).associateWith { version ->
            val path = if (version == 3) "scene.json" else "v$version/scene.json"
            val json = javaClass.classLoader!!.getResourceAsStream(path)!!.bufferedReader().use { it.readText() }
            FixtureScenePackRepository(json)
        }
        val catalog = VersionedScenePackRepository(repositories)
        for (version in 1..3) {
            val pack = (catalog.loadScenePack("west_lake", version) as Outcome.Success).value
            assertEquals(version, pack.scenePackVersion)
            assertEquals(if (version == 1) 1 else 2, pack.dialectPhrases.size)
        }
        assertTrue(catalog.loadScenePack("west_lake", 4) is Outcome.Failure)
    }
    private class Fixed(private val version: Int) : ScenePackRepository {
        override suspend fun loadScenePack(scenePackId: String, scenePackVersion: Int): Outcome<ScenePack> =
            if (scenePackId == "west_lake" && scenePackVersion == version)
                Outcome.Success(ScenePack("west_lake", version, 1, emptyList(), emptyList(), emptyList(),
                    emptyList(), emptyList(), emptyList()))
            else Outcome.Failure(ErrorCode.NOT_FOUND)
    }

    @Test
    fun resolvesTheBundleVersionBoundToTheTrip() = runBlocking {
        val repo = VersionedScenePackRepository(mapOf(1 to Fixed(1), 2 to Fixed(2)))
        val v1 = repo.loadScenePack("west_lake", 1) as Outcome.Success
        val v2 = repo.loadScenePack("west_lake", 2) as Outcome.Success
        assertEquals(1, v1.value.scenePackVersion)
        assertEquals(2, v2.value.scenePackVersion)
        assertTrue(repo.loadScenePack("west_lake", 3) is Outcome.Failure)
        assertTrue(repo.loadScenePack("other", 2) is Outcome.Failure)
    }
}
