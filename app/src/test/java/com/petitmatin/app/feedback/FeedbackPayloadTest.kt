package com.petitmatin.app.feedback

import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackPayloadTest {

    @Test
    fun buildsCleanJsonPayloadWithEscaping() {
        val payload = FeedbackPayload(
            category = FeedbackCategory.IDEA,
            message = "  Ajouter \"pluie douce\"\nle matin  ",
            appVersion = "1.2.0",
            deviceInfo = "Pixel 8 (Android 15)",
        )
        val json = payload.toJsonString()
        assertTrue(json.contains("\"category\":\"💡 Idée\""))
        assertTrue(json.contains("\"message\":\"Ajouter \\\"pluie douce\\\"\\nle matin\""))
        assertTrue(json.contains("\"version\":\"v1.2.0\""))
        assertTrue(json.contains("\"device\":\"Pixel 8 (Android 15)\""))
    }
}
