package io.github.xororz.localdream.service.remotehost

import io.github.xororz.localdream.remote.RemoteHostStatus
import io.github.xororz.localdream.remote.RemoteProtocol
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteHostRulesTest {
    private val stopAction = "io.github.xororz.localdream.STOP_REMOTE_HOST"
    private val ditResolutionError = "DiT resolution must be 512..2048 in 64-pixel steps"

    @Test
    fun intentRulesStopOnlyForExactStopAction() {
        assertEquals(RemoteHostAction.Stop, RemoteHostIntentRules.parseAction(stopAction, stopAction))
        assertEquals(RemoteHostAction.Start, RemoteHostIntentRules.parseAction(null, stopAction))
        assertEquals(RemoteHostAction.Start, RemoteHostIntentRules.parseAction("", stopAction))
        assertEquals(RemoteHostAction.Start, RemoteHostIntentRules.parseAction("start", stopAction))
        assertEquals(RemoteHostAction.Start, RemoteHostIntentRules.parseAction(stopAction.lowercase(), stopAction))
        assertEquals(RemoteHostAction.Start, RemoteHostIntentRules.parseAction("$stopAction ", stopAction))
    }

    @Test
    fun selectRequestParsesDefaultsAndExplicitFields() {
        assertEquals(
            RemoteHostSelectRequest(modelId = "", width = 512, height = 512),
            RemoteHostSelectRules.parseRequest(JSONObject()),
        )
        assertEquals(
            RemoteHostSelectRequest(modelId = "zimage", width = 1024, height = 1472),
            RemoteHostSelectRules.parseRequest(
                JSONObject()
                    .put("model_id", "zimage")
                    .put("width", 1024)
                    .put("height", 1472),
            ),
        )
    }

    @Test
    fun selectUpscalerSkipsLookupAndResolutionValidation() {
        var lookups = 0
        val decision = RemoteHostSelectRules.resolve(
            request = RemoteHostSelectRequest(RemoteProtocol.UPSCALER_MODEL_ID, 1000, 1000),
            upscalerBackendType = "upscaler",
            findDownloadedModel = {
                lookups += 1
                null
            },
        )
        assertEquals(0, lookups)
        assertEquals(
            RemoteHostSelectDecision.Start(
                RemoteHostBackendStart(RemoteProtocol.UPSCALER_MODEL_ID, "upscaler", 1000, 1000),
            ),
            decision,
        )
    }

    @Test
    fun selectUnknownModelReturns404() {
        val requestedIds = mutableListOf<String>()
        val decision = RemoteHostSelectRules.resolve(
            request = RemoteHostSelectRequest("missing", 512, 512),
            upscalerBackendType = "upscaler",
            findDownloadedModel = { id ->
                requestedIds += id
                null
            },
        )
        assertEquals(listOf("missing"), requestedIds)
        assertEquals(RemoteHostSelectDecision.Error(404, "model not found"), decision)
    }

    @Test
    fun selectDitRejectsResolutionOutsideBoundsOrGrid() {
        val invalidSizes = listOf(
            448 to 512,
            512 to 448,
            2112 to 512,
            512 to 2112,
            512 to 513,
            576 to 1000,
            0 to 512,
        )
        for ((width, height) in invalidSizes) {
            val decision = RemoteHostSelectRules.resolve(
                request = RemoteHostSelectRequest("zimage", width, height),
                upscalerBackendType = "upscaler",
                findDownloadedModel = { RemoteHostSelectableModel("zimage", isDit = true) },
            )
            assertEquals(
                "size ${width}x$height",
                RemoteHostSelectDecision.Error(400, ditResolutionError),
                decision,
            )
        }
    }

    @Test
    fun selectDitAcceptsBoundaryAndSteppedResolutions() {
        val validSizes = listOf(
            512 to 512,
            576 to 1024,
            1024 to 1472,
            2048 to 2048,
        )
        for ((width, height) in validSizes) {
            val decision = RemoteHostSelectRules.resolve(
                request = RemoteHostSelectRequest("zimage", width, height),
                upscalerBackendType = "upscaler",
                findDownloadedModel = { RemoteHostSelectableModel("zimage", isDit = true) },
            )
            assertEquals(
                RemoteHostSelectDecision.Start(
                    RemoteHostBackendStart("zimage", "zimage", width, height),
                ),
                decision,
            )
        }
    }

    @Test
    fun selectNonDitModelKeepsLegacyFreeResolution() {
        val decision = RemoteHostSelectRules.resolve(
            request = RemoteHostSelectRequest("sd15", 333, 777),
            upscalerBackendType = "upscaler",
            findDownloadedModel = { RemoteHostSelectableModel("sd15npu", isDit = false) },
        )
        assertEquals(
            RemoteHostSelectDecision.Start(RemoteHostBackendStart("sd15", "sd15npu", 333, 777)),
            decision,
        )
    }

    @Test
    fun stopTargetParsingTreatsMissingOrEmptyAsLegacyStop() {
        assertNull(RemoteHostStopRules.parseTargetModelId(JSONObject()))
        assertNull(RemoteHostStopRules.parseTargetModelId(JSONObject().put("model_id", "")))
        assertEquals("m1", RemoteHostStopRules.parseTargetModelId(JSONObject().put("model_id", "m1")))
    }

    @Test
    fun stopDecisionIgnoresOnlyStaleTargetedStops() {
        assertEquals(RemoteHostStopDecision.Stop, RemoteHostStopRules.decide(null, "m1"))
        assertEquals(RemoteHostStopDecision.Stop, RemoteHostStopRules.decide(null, null))
        assertEquals(RemoteHostStopDecision.Stop, RemoteHostStopRules.decide("m1", "m1"))
        assertEquals(RemoteHostStopDecision.Ignore, RemoteHostStopRules.decide("m1", "m2"))
        assertEquals(RemoteHostStopDecision.Ignore, RemoteHostStopRules.decide("m1", null))
    }

    @Test
    fun statusRulesMapEachBackendPhase() {
        assertEquals(
            RemoteHostStatus(null, RemoteProtocol.STATE_IDLE, null, null, null, null),
            RemoteHostStatusRules.toStatus(
                RemoteHostBackendSnapshot(
                    phase = RemoteHostBackendPhase.Idle,
                    servingModelId = "stale-model",
                    message = "stale-message",
                    errorModelId = "stale-error",
                    width = 1024,
                    height = 768,
                ),
            ),
        )
        assertEquals(
            RemoteHostStatus("m1", RemoteProtocol.STATE_STARTING, null, null, 768, 1024),
            RemoteHostStatusRules.toStatus(
                RemoteHostBackendSnapshot(
                    phase = RemoteHostBackendPhase.Starting,
                    servingModelId = "m1",
                    message = "ignored",
                    errorModelId = "ignored",
                    width = 768,
                    height = 1024,
                ),
            ),
        )
        assertEquals(
            RemoteHostStatus("m1", RemoteProtocol.STATE_RUNNING, null, null, 768, 1024),
            RemoteHostStatusRules.toStatus(
                RemoteHostBackendSnapshot(
                    phase = RemoteHostBackendPhase.Running,
                    servingModelId = "m1",
                    message = "ignored",
                    errorModelId = "ignored",
                    width = 768,
                    height = 1024,
                ),
            ),
        )
        assertEquals(
            RemoteHostStatus("m1", RemoteProtocol.STATE_ERROR, "boom", "m2", 768, 1024),
            RemoteHostStatusRules.toStatus(
                RemoteHostBackendSnapshot(
                    phase = RemoteHostBackendPhase.Error,
                    servingModelId = "m1",
                    message = "boom",
                    errorModelId = "m2",
                    width = 768,
                    height = 1024,
                ),
            ),
        )
    }

    @Test
    fun statusJsonCarriesNullsAndErrorDetails() {
        val running = RemoteHostStatusRules.toStatus(
            RemoteHostBackendSnapshot(
                phase = RemoteHostBackendPhase.Running,
                servingModelId = "m1",
                width = 768,
                height = 1024,
            ),
        ).toJson()
        assertEquals("running", running.getString("state"))
        assertEquals("m1", running.getString("serving_model_id"))
        assertTrue(running.has("message") && running.isNull("message"))
        assertTrue(running.has("error_model_id") && running.isNull("error_model_id"))
        assertEquals(768, running.getInt("width"))
        assertEquals(1024, running.getInt("height"))

        val error = RemoteHostStatusRules.toStatus(
            RemoteHostBackendSnapshot(
                phase = RemoteHostBackendPhase.Error,
                servingModelId = "m1",
                message = "boom",
                errorModelId = "m2",
                width = 1024,
                height = 1472,
            ),
        ).toJson()
        assertEquals("error", error.getString("state"))
        assertEquals("boom", error.getString("message"))
        assertEquals("m2", error.getString("error_model_id"))
        assertEquals(1024, error.getInt("width"))
        assertEquals(1472, error.getInt("height"))
    }

    @Test
    fun notificationContractConstantsStayStable() {
        assertEquals("remote_host_channel", RemoteHostNotificationRules.CHANNEL_ID)
        assertEquals(4, RemoteHostNotificationRules.NOTIFICATION_ID)
        assertEquals("Remote Host", RemoteHostNotificationRules.CHANNEL_NAME)
        assertEquals("Host mode for remote control", RemoteHostNotificationRules.CHANNEL_DESCRIPTION)
    }

    @Test
    fun apiResponseEnvelopesCarryExpectedBodies() {
        val okBody = RemoteHostApiResponses.okBody()
        assertTrue(okBody.getBoolean("ok"))
        assertFalse(okBody.has("ignored"))
        assertFalse(okBody.has("error"))

        val ignored = RemoteHostApiResponses.stopIgnoredBody()
        assertTrue(ignored.getBoolean("ok"))
        assertTrue(ignored.getBoolean("ignored"))

        val okResponse = RemoteHostApiResponses.okResponse()
        assertEquals(200, okResponse.code)
        assertTrue(okResponse.body.getBoolean("ok"))

        val errorResponse = RemoteHostApiResponses.errorResponse(404, "not found")
        assertEquals(404, errorResponse.code)
        assertEquals("not found", errorResponse.body.getString("error"))
        assertFalse(errorResponse.body.has("ok"))

        val customBody = RemoteHostApiResponses.errorBody("custom")
        val custom = RemoteHostApiResponses.response(422, customBody)
        assertEquals(422, custom.code)
        assertEquals("custom", custom.body.getString("error"))
    }
}
