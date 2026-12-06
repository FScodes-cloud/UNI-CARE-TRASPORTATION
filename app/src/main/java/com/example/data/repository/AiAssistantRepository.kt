package com.example.data.repository

import android.util.Log
import com.example.data.firebase.OperationType
import com.example.data.firebase.extractRootFirestoreError
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.Bus
import com.example.data.model.BusRoute
import com.example.data.model.BusStop
import com.example.data.model.ChatLog
import com.example.data.model.Helpline
import com.example.data.model.TransportNotification
import com.example.data.model.Trip
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

private const val TAG = "AiAssistantRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_REQUESTS_PER_MINUTE = 10

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class AiAssistantRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val requestTimestampsMs = mutableListOf<Long>()

    private val systemPrompt = content {
        text(
            """
            You are UniRide AI, the smart university transport assistant for the University of Azad Jammu & Kashmir (UAJK), Muzaffarabad.
            STRICT GROUNDING RULES:
            1. Answer ONLY using the live database context supplied in the prompt.
            2. NEVER invent bus GPS coordinates, arrival times, seat counts, schedules, or delay reasons.
            3. If a piece of information is missing or unavailable in the supplied context, clearly state that it cannot currently be verified from live records.
            4. Keep answers concise, clear, and student-friendly (2-4 short sentences or neat bullets).
            5. Never ask for or output personal student information.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
                maxOutputTokens = 1024
            },
            systemInstruction = systemPrompt
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun observeChatLogs(userId: String): Flow<List<ChatLog>> =
        db.collection("chat_logs")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val root = extractRootFirestoreError(error)
                handleFirestoreError(root, OperationType.LIST, "chat_logs")
                throw root
            }

    /**
     * Builds grounded, PII-free transport context from live Firestore records.
     */
    fun buildGroundedTransportContext(
        section: String,
        selectedRoute: BusRoute?,
        selectedStop: BusStop?,
        routes: List<BusRoute>,
        stops: List<BusStop>,
        buses: List<Bus>,
        trips: List<Trip>,
        notifications: List<TransportNotification>,
        helplines: List<Helpline>,
        etaSummary: String?
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Student Section Preference: $section")
        if (selectedRoute != null) {
            sb.appendLine("Selected Route: ${selectedRoute.routeCode} - ${selectedRoute.routeName} (${selectedRoute.section}, ${selectedRoute.distanceKm} km, est ${selectedRoute.estimatedDurationMinutes} mins)")
        } else {
            sb.appendLine("Selected Route: None selected yet")
        }
        if (selectedStop != null) {
            sb.appendLine("Selected Pickup Stop: ${selectedStop.stopName} (waiting students: ${selectedStop.waitingCount})")
        }
        if (!etaSummary.isNullOrBlank()) {
            sb.appendLine("Live ETA Calculation: $etaSummary")
        }

        sb.appendLine("\nActive Routes:")
        routes.filter { it.active }.forEach { r ->
            val routeStops = stops.filter { it.routeId == r.id }.sortedBy { it.stopSequence }.joinToString(" -> ") { it.stopName }
            sb.appendLine("- ${r.routeCode} (${r.section}): ${r.routeName} | Stops: $routeStops")
        }

        sb.appendLine("\nToday's Buses & Trips:")
        if (trips.isEmpty()) {
            sb.appendLine("- No scheduled trips currently found in database.")
        } else {
            trips.forEach { t ->
                val bus = buses.firstOrNull { it.id == t.busId }
                val gps = if (bus?.lastLat != null && bus.lastLng != null) {
                    "GPS(${String.format("%.4f", bus.lastLat)}, ${String.format("%.4f", bus.lastLng)})"
                } else {
                    "GPS unavailable"
                }
                sb.appendLine(
                    "- ${t.busCode} [${t.section}] on ${t.routeName} | Status: ${t.tripStatus} | Dep: ${t.scheduledDeparture} | " +
                        "Seats: ${t.availableSeats}/${t.totalSeats} | Delay: ${t.delayMinutes}m" +
                        (t.delayReason?.let { " (Reason: $it)" } ?: "") +
                        " | $gps"
                )
            }
        }

        sb.appendLine("\nRecent Alerts & Notices:")
        notifications.take(5).forEach { n ->
            sb.appendLine("- [${n.notificationType}] ${n.title}: ${n.message}")
        }

        sb.appendLine("\nTransport Helplines:")
        helplines.filter { it.active }.forEach { h ->
            sb.appendLine("- ${h.department} (${h.contactName}): ${h.contactNumber}")
        }
        return sb.toString()
    }

    suspend fun askTransportAssistant(
        question: String,
        groundedContext: String,
        routeContextId: String?,
        onStreamingChunk: (String) -> Unit
    ): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Sign in required to use UniRide AI."))

        val cleanQuestion = question.trim().take(500)
        if (cleanQuestion.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter a transport question."))
        }

        // Rate limiting: sliding 60-second window
        val now = System.currentTimeMillis()
        synchronized(requestTimestampsMs) {
            requestTimestampsMs.removeAll { now - it > 60_000L }
            if (requestTimestampsMs.size >= MAX_REQUESTS_PER_MINUTE) {
                return Result.failure(
                    IllegalStateException("Rate limit reached (max $MAX_REQUESTS_PER_MINUTE questions/minute). Please wait a moment.")
                )
            }
            requestTimestampsMs.add(now)
        }

        val prompt = """
            LIVE UNIVERSITY TRANSPORT DATABASE CONTEXT:
            $groundedContext

            STUDENT QUESTION:
            $cleanQuestion
        """.trimIndent()

        return try {
            val fullAnswer = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onStreamingChunk(buffer.toString())
                    }
                }
                buffer.toString().trim()
            }

            if (fullAnswer.isBlank()) {
                return Result.failure(IllegalStateException("AI assistant returned an empty response."))
            }

            // Persist conversation log to Firestore
            val logRef = db.collection("chat_logs").document()
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "question" to cleanQuestion,
                "answer" to fullAnswer.take(4000),
                "routeContextId" to routeContextId?.takeIf { it.isNotBlank() },
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            runCatching { logRef.set(payload).await() }
                .onFailure { handleFirestoreError(it, OperationType.CREATE, logRef.path) }

            Result.success(fullAnswer)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI assistant timed out", e)
            Result.failure(IllegalStateException("AI assistant timed out. Check live bus cards or try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI assistant failed", e)
            Result.failure(e)
        }
    }

    /**
     * Generates a concise, grounded student alert explanation using Gemini when a driver reports a delay/issue.
     */
    suspend fun generateSmartAlertExplanation(
        busCode: String,
        routeName: String,
        delayMinutes: Long,
        driverReportedReason: String
    ): String? {
        return try {
            val prompt = """
                Write a single short, calm, student-friendly transport alert sentence (max 30 words).
                Use ONLY these verified facts—do not invent any extra reason or arrival time:
                - Bus: $busCode
                - Route: $routeName
                - Reported Delay: $delayMinutes minutes
                - Driver Reported Reason: $driverReportedReason
            """.trimIndent()
            val response = runWithFallback { model ->
                model.generateContent(prompt)
            }
            response.text?.trim()?.take(400)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Smart alert Gemini explanation unavailable; using deterministic message", e)
            null
        }
    }
}
