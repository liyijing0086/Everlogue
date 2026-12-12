package com.everlogue.app.di

import everlogue.contracts.ErrorCode
import everlogue.contracts.Outcome
import everlogue.contracts.ScenePack
import everlogue.contracts.ScenePackRepository

/**
 * Keeps the bound content version per trip: restored v1 journeys resolve the v1 bundle while new
 * journeys use the latest bundle. Each version is parsed by its own fixture repository.
 */
class VersionedScenePackRepository(
    private val byVersion: Map<Int, ScenePackRepository>,
) : ScenePackRepository {
    override suspend fun loadScenePack(scenePackId: String, scenePackVersion: Int): Outcome<ScenePack> =
        byVersion[scenePackVersion]?.loadScenePack(scenePackId, scenePackVersion)
            ?: Outcome.Failure(ErrorCode.NOT_FOUND)
}