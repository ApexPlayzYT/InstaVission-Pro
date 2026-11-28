package com.example

import com.example.data.SocialRepository
import com.example.service.ModerationService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun moderation_blocksAbusiveWordsAndOversizedText() {
        assertNull(ModerationService.validateText("Creative sunset reel!", maxLength = 220, fieldName = "caption"))
        assertNotNull(ModerationService.validateText("This is stupid", maxLength = 220, fieldName = "caption"))
        assertNotNull(ModerationService.validateText("a".repeat(221), maxLength = 220, fieldName = "caption"))
    }

    @Test
    fun usernameValidation_enforcesLengthAndCharacters() {
        assertNull(ModerationService.validateUsername("alex.pro_99"))
        assertNotNull(ModerationService.validateUsername(""))
        assertNotNull(ModerationService.validateUsername("waytoolongusername"))
        assertNotNull(ModerationService.validateUsername("bad handle!"))
    }

    @Test
    fun chatIdFor_isDeterministicRegardlessOfOrder() {
        assertEquals("alice_bob", SocialRepository.chatIdFor("alice", "bob"))
        assertEquals("alice_bob", SocialRepository.chatIdFor("bob", "alice"))
    }
}
