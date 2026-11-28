package io.thernal.console.agent.ui.bridge

import io.thernal.console.agent.AgentRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals

class AgentRedactorTest {
    private val redactor = AgentRedactor(AgentRedactor.DEFAULT_KEYS + "pin")

    @Test
    fun `json members are masked whatever their value`() {
        val text = """{"accessToken": "abc\"def", "user": "ali", "pinCode": 1234, "nested": {"password":"p"}}"""

        assertEquals(
            """{"accessToken": "[redacted]", "user": "ali", "pinCode": "[redacted]", "nested": {"password":"[redacted]"}}""",
            redactor.redact(text),
        )
    }

    @Test
    fun `a string value ends at its first unescaped quote and one cut off stays as it was`() {
        val text = """{"secret": "a\\", "user": "ali", "token": "b\"c\\\"", "password": "cut off"""

        assertEquals(
            """{"secret": "[redacted]", "user": "ali", "token": "[redacted]", "password": "cut off""",
            redactor.redact(text),
        )
    }

    @Test
    fun `long secrets are masked on a worker thread`(): TestResult {
        return runTest {
            val token = "a".repeat(LONG_VALUE_LENGTH)
            val escapedQuotes = "\\\"".repeat(LONG_VALUE_LENGTH)
            val digits = "1".repeat(LONG_VALUE_LENGTH)
            val record = AgentRecord(
                id = "1",
                timeMillis = 0,
                summary = "Sign in",
                detail = """{"idToken": "$token", "user": "ali", "refreshToken": "$escapedQuotes", "pin": $digits}""" +
                    "\nGET /refresh?token=$token HTTP/1.1\nAuthorization: Bearer $token",
            )

            val detail = withContext(Dispatchers.Default) { redactor.redact(record).detail }

            assertEquals(
                """{"idToken": "[redacted]", "user": "ali", "refreshToken": "[redacted]", "pin": "[redacted]"}""" +
                    "\nGET /refresh?token=[redacted] HTTP/1.1\nAuthorization: [redacted]",
                detail,
            )
        }
    }

    @Test
    fun `query parameters and header lines are masked`() {
        val text = "GET /login?user=ali&token=abc123 HTTP/1.1\nAuthorization: Bearer xyz\nAccept: */*"

        assertEquals(
            "GET /login?user=ali&token=[redacted] HTTP/1.1\nAuthorization: [redacted]\nAccept: */*",
            redactor.redact(text),
        )
    }

    @Test
    fun `record fields with a sensitive key are masked`() {
        val record = AgentRecord(
            id = "1",
            timeMillis = 0,
            summary = "Login",
            fields = mapOf("sessionToken" to "abc", "status" to "200"),
        )

        assertEquals(mapOf("sessionToken" to "[redacted]", "status" to "200"), redactor.redact(record).fields)
    }

    private companion object {
        const val LONG_VALUE_LENGTH = 20_000
    }
}
