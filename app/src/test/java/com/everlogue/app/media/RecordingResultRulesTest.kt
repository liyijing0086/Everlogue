package com.everlogue.app.media

import everlogue.contracts.DialectResult
import everlogue.contracts.Outcome
import everlogue.contracts.TaskDefinition
import everlogue.contracts.TaskType
import everlogue.trip.FixtureTaskRules
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingResultRulesTest {
    private val rules = FixtureTaskRules { it == "rec-1" }
    private val definition = TaskDefinition("dialect_01", TaskType.DIALECT,
        allowedPhraseIds = setOf("phrase_01"))

    @Test
    fun optionalRecordingIsValidatedAgainstOwnership() = runBlocking {
        assertTrue(rules.validateTaskResult(definition, DialectResult("phrase_01", true, null)) is Outcome.Success)
        assertTrue(rules.validateTaskResult(definition, DialectResult("phrase_01", true, "rec-1")) is Outcome.Success)
        assertTrue(rules.validateTaskResult(definition, DialectResult("phrase_01", true, "rec-2")) is Outcome.Failure)
        assertTrue(rules.validateTaskResult(definition, DialectResult("phrase_01", true, " ")) is Outcome.Failure)
    }

    @Test
    fun confirmationStillRequiresPlayedSample() = runBlocking {
        assertTrue(rules.validateTaskResult(definition, DialectResult("phrase_01", false, "rec-1")) is Outcome.Failure)
    }
}