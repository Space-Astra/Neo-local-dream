package io.github.xororz.localdream.service.remotehost

import io.github.xororz.localdream.remote.RemoteCatalog
import io.github.xororz.localdream.remote.RemoteModelDefaults
import io.github.xororz.localdream.remote.RemoteModelInfo
import io.github.xororz.localdream.remote.RemoteProtocol
import io.github.xororz.localdream.remote.RemoteUpscalerInfo
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteHostApiHandlerTest {
    private class Fixture {
        var catalog = RemoteCatalog(useImg2img = true, models = emptyList(), upscalers = emptyList())
        var findModel: (String) -> RemoteHostSelectableModel? = { null }
        var startAction: (RemoteHostBackendStart) -> Unit = { started += it }
        var stopAction: () -> Unit = {}
        var snapshot = RemoteHostBackendSnapshot(
            phase = RemoteHostBackendPhase.Idle,
            servingModelId = null,
        )
        var versionName = "3.1.0-alpha.1"
        var deviceName = "Test Host"
        var upscalerBackendType = "upscaler"
        val started = mutableListOf<RemoteHostBackendStart>()
        var stopCalls = 0
        val infoLogs = mutableListOf<String>()
        val errorLogs = mutableListOf<Pair<String, Exception>>()

        val handler = RemoteHostApiHandler(
            versionName = { versionName },
            deviceName = { deviceName },
            loadCatalog = { catalog },
            findDownloadedModel = { id -> findModel(id) },
            startBackend = { request -> startAction(request) },
            stopBackend = {
                stopCalls += 1
                stopAction()
            },
            readBackendSnapshot = { snapshot },
            upscalerBackendType = upscalerBackendType,
            logInfo = { message -> infoLogs += message },
            logError = { message, error -> errorLogs += message to error },
        )
    }

    @Test
    fun infoSerializesProtocolAndInjectedIdentity() {
        val fixture = Fixture()
        fixture.versionName = "9.9.9"
        fixture.deviceName = "Living Room Phone"

        val json = fixture.handler.info()

        assertEquals(RemoteProtocol.APP_ID, json.getString("app"))
        assertEquals(RemoteProtocol.PROTOCOL_VERSION, json.getInt("protocol"))
        assertEquals("9.9.9", json.getString("version"))
        assertEquals("Living Room Phone", json.getString("device"))
    }

    @Test
    fun modelsSerializesCatalogFromInjectedLoader() {
        val fixture = Fixture()
        fixture.catalog = RemoteCatalog(
            useImg2img = false,
            models = listOf(
                RemoteModelInfo(
                    id = "m1",
                    name = "Model One",
                    description = "desc",
                    runOnCpu = false,
                    isSdxl = false,
                    isAnima = false,
                    ditKind = "",
                    isCustom = false,
                    generationSize = 512,
                    defaults = RemoteModelDefaults("p", "n", 20f, 7f, "dpm"),
                    resolutions = listOf(512 to 512, 768 to 768),
                ),
            ),
            upscalers = listOf(RemoteUpscalerInfo("upscaler_anime", "/data/upscaler_anime.bin")),
        )

        val json = fixture.handler.models()

        assertFalse(json.getBoolean("use_img2img"))
        val models = json.getJSONArray("models")
        assertEquals(1, models.length())
        assertEquals("m1", models.getJSONObject(0).getString("id"))
        val upscalers = json.getJSONArray("upscalers")
        assertEquals(1, upscalers.length())
        assertEquals("/data/upscaler_anime.bin", upscalers.getJSONObject(0).getString("path"))
    }

    @Test
    fun selectUpscalerStartsBackendWithoutRepositoryLookup() {
        val fixture = Fixture()
        var lookups = 0
        fixture.findModel = {
            lookups += 1
            null
        }

        val response = fixture.handler.select(
            JSONObject()
                .put("model_id", RemoteProtocol.UPSCALER_MODEL_ID)
                .put("width", 768)
                .put("height", 1024),
        )

        assertEquals(200, response.code)
        assertTrue(response.body.getBoolean("ok"))
        assertFalse(response.body.has("error"))
        assertEquals(0, lookups)
        assertEquals(
            listOf(RemoteHostBackendStart(RemoteProtocol.UPSCALER_MODEL_ID, "upscaler", 768, 1024)),
            fixture.started,
        )

        val stop = fixture.handler.stop(JSONObject().put("model_id", RemoteProtocol.UPSCALER_MODEL_ID))
        assertTrue(stop.getBoolean("ok"))
        assertFalse(stop.has("ignored"))
        assertEquals(1, fixture.stopCalls)
    }

    @Test
    fun selectDownloadedModelUsesModelBackendAndDefaultSize() {
        val fixture = Fixture()
        val requestedIds = mutableListOf<String>()
        fixture.findModel = { id ->
            requestedIds += id
            RemoteHostSelectableModel(backendType = "sd15npu", isDit = false)
        }

        val response = fixture.handler.select(JSONObject().put("model_id", "sd15"))

        assertEquals(200, response.code)
        assertTrue(response.body.getBoolean("ok"))
        assertEquals(listOf("sd15"), requestedIds)
        assertEquals(
            listOf(RemoteHostBackendStart("sd15", "sd15npu", 512, 512)),
            fixture.started,
        )
    }

    @Test
    fun selectMissingModelReturns404AndDoesNotStart() {
        val fixture = Fixture()
        var lookups = 0
        fixture.findModel = {
            lookups += 1
            null
        }

        val response = fixture.handler.select(JSONObject().put("model_id", "missing"))

        assertEquals(1, lookups)
        assertEquals(404, response.code)
        assertEquals("model not found", response.body.getString("error"))
        assertFalse(response.body.has("ok"))
        assertTrue(fixture.started.isEmpty())
    }

    @Test
    fun selectDitRejectsUnsupportedResolutionWith400() {
        val fixture = Fixture()
        fixture.findModel = { RemoteHostSelectableModel(backendType = "zimage", isDit = true) }

        val response = fixture.handler.select(
            JSONObject()
                .put("model_id", "zimage")
                .put("width", 768)
                .put("height", 1000),
        )

        assertEquals(400, response.code)
        assertEquals(
            "DiT resolution must be 512..2048 in 64-pixel steps",
            response.body.getString("error"),
        )
        assertTrue(fixture.started.isEmpty())
    }

    @Test
    fun selectDitAcceptsSupportedResolution() {
        val fixture = Fixture()
        fixture.findModel = { id -> RemoteHostSelectableModel(backendType = "zimage", isDit = true) }

        val response = fixture.handler.select(
            JSONObject()
                .put("model_id", "zimage")
                .put("width", 1024)
                .put("height", 1472),
        )

        assertEquals(200, response.code)
        assertTrue(response.body.getBoolean("ok"))
        assertEquals(
            listOf(RemoteHostBackendStart("zimage", "zimage", 1024, 1472)),
            fixture.started,
        )
    }

    @Test
    fun selectBackendStartFailureReturns500AndForgetsSelection() {
        val fixture = Fixture()
        fixture.findModel = { id -> RemoteHostSelectableModel(backendType = "sd15npu", isDit = false) }
        fixture.startAction = { throw IllegalStateException("rejected") }

        val response = fixture.handler.select(JSONObject().put("model_id", "m1"))

        assertEquals(500, response.code)
        assertEquals("backend start rejected", response.body.getString("error"))
        assertFalse(response.body.has("ok"))
        assertEquals(1, fixture.errorLogs.size)
        assertEquals("failed to start backend for remote select", fixture.errorLogs[0].first)
        assertTrue(fixture.started.isEmpty())

        val stop = fixture.handler.stop(JSONObject().put("model_id", "m1"))
        assertTrue(stop.getBoolean("ok"))
        assertTrue(stop.getBoolean("ignored"))
        assertEquals(0, fixture.stopCalls)
    }

    @Test
    fun stopWithoutTargetStopsUnconditionallyAndClearsSelection() {
        val fixture = Fixture()
        fixture.findModel = { id -> RemoteHostSelectableModel(backendType = "sd15npu", isDit = false) }
        fixture.handler.select(JSONObject().put("model_id", "m1"))

        val stop = fixture.handler.stop(JSONObject())

        assertTrue(stop.getBoolean("ok"))
        assertFalse(stop.has("ignored"))
        assertEquals(1, fixture.stopCalls)

        val again = fixture.handler.stop(JSONObject().put("model_id", "m1"))
        assertTrue(again.getBoolean("ignored"))
        assertEquals(1, fixture.stopCalls)
    }

    @Test
    fun stopTargetingCurrentSelectionStopsOnce() {
        val fixture = Fixture()
        fixture.findModel = { id -> RemoteHostSelectableModel(backendType = "sd15npu", isDit = false) }
        fixture.handler.select(JSONObject().put("model_id", "m1"))

        val stop = fixture.handler.stop(JSONObject().put("model_id", "m1"))
        assertTrue(stop.getBoolean("ok"))
        assertFalse(stop.has("ignored"))
        assertEquals(1, fixture.stopCalls)

        val stale = fixture.handler.stop(JSONObject().put("model_id", "m1"))
        assertTrue(stale.getBoolean("ignored"))
        assertEquals(1, fixture.stopCalls)
    }

    @Test
    fun stopStaleTargetIsIgnoredAndLogsCurrentSelection() {
        val fixture = Fixture()
        fixture.findModel = { id -> RemoteHostSelectableModel(backendType = "sd15npu", isDit = false) }
        fixture.handler.select(JSONObject().put("model_id", "m1"))
        fixture.handler.select(JSONObject().put("model_id", "m2"))

        val stale = fixture.handler.stop(JSONObject().put("model_id", "m1"))
        assertTrue(stale.getBoolean("ok"))
        assertTrue(stale.getBoolean("ignored"))
        assertEquals(0, fixture.stopCalls)
        assertEquals(listOf("ignore stale stop for m1 (now m2)"), fixture.infoLogs)

        val current = fixture.handler.stop(JSONObject().put("model_id", "m2"))
        assertTrue(current.getBoolean("ok"))
        assertFalse(current.has("ignored"))
        assertEquals(1, fixture.stopCalls)
    }

    @Test
    fun stopBackendFailureStillReturnsOkAndClearsSelection() {
        val fixture = Fixture()
        fixture.findModel = { id -> RemoteHostSelectableModel(backendType = "sd15npu", isDit = false) }
        fixture.handler.select(JSONObject().put("model_id", "m1"))
        fixture.stopAction = { throw IllegalStateException("stop failed") }

        val stop = fixture.handler.stop(JSONObject().put("model_id", "m1"))
        assertTrue(stop.getBoolean("ok"))
        assertFalse(stop.has("error"))
        assertFalse(stop.has("ignored"))
        assertEquals(1, fixture.stopCalls)
        assertEquals(1, fixture.errorLogs.size)
        assertEquals("failed to stop backend for remote stop", fixture.errorLogs[0].first)

        val again = fixture.handler.stop(JSONObject().put("model_id", "m1"))
        assertTrue(again.getBoolean("ignored"))
        assertEquals(1, fixture.stopCalls)
    }

    @Test
    fun emptyStopModelIdIsTreatedAsLegacyStop() {
        val fixture = Fixture()
        fixture.findModel = { id -> RemoteHostSelectableModel(backendType = "sd15npu", isDit = false) }
        fixture.handler.select(JSONObject().put("model_id", "m1"))

        val stop = fixture.handler.stop(JSONObject().put("model_id", ""))

        assertTrue(stop.getBoolean("ok"))
        assertFalse(stop.has("ignored"))
        assertEquals(1, fixture.stopCalls)
        assertTrue(fixture.infoLogs.isEmpty())
    }

    @Test
    fun statusReturnsMappedSnapshotJson() {
        val fixture = Fixture()
        fixture.snapshot = RemoteHostBackendSnapshot(
            phase = RemoteHostBackendPhase.Error,
            servingModelId = "m1",
            message = "boom",
            errorModelId = "m2",
            width = 1024,
            height = 768,
        )

        val json = fixture.handler.status()

        assertEquals("error", json.getString("state"))
        assertEquals("m1", json.getString("serving_model_id"))
        assertEquals("boom", json.getString("message"))
        assertEquals("m2", json.getString("error_model_id"))
        assertEquals(1024, json.getInt("width"))
        assertEquals(768, json.getInt("height"))
    }
}
