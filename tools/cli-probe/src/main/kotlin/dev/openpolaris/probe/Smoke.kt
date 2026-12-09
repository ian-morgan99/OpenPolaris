package dev.openpolaris.probe

import dev.openpolaris.core.protocol.CommandTable
import dev.openpolaris.core.protocol.CommandBuilder
import dev.openpolaris.core.protocol.ResponseParser
import dev.openpolaris.core.protocol.command
import dev.openpolaris.core.protocol.commandWithSubtype
import dev.openpolaris.core.protocol.Codes
import java.net.InetSocketAddress
import java.net.Socket

private fun log(s: String) { println(s); System.out.flush() }

fun main(args: Array<String>) {
    val host = args.getOrNull(0) ?: "127.0.0.1"
    val port = args.getOrNull(1)?.toIntOrNull() ?: 9099
    val destructive = System.getenv("DESTRUCTIVE")?.toBooleanStrictOrNull() == true
    val allowCapture = System.getenv("ALLOW_CAPTURE")?.toBooleanStrictOrNull() == true
    val allowUnverifiedCamera = System.getenv("ALLOW_UNVERIFIED_CAMERA")?.toBooleanStrictOrNull() == true
    val allowUnsafeProtocol = System.getenv("ALLOW_UNSAFE_PROTOCOL")?.toBooleanStrictOrNull() == true

    runSmoke(host, port, destructive, allowCapture, allowUnverifiedCamera, allowUnsafeProtocol)
}

internal fun runSmoke(
    host: String,
    port: Int,
    destructive: Boolean,
    allowCapture: Boolean,
    allowUnverifiedCamera: Boolean = false,
    allowUnsafeProtocol: Boolean = false,
    responseWindowMs: Long = 5_000,
) {
    log("OpenPolaris smoke test -> $host:$port  (destructive=$destructive capture=$allowCapture)")

    val pass = mutableListOf<String>()
    val fail = mutableListOf<String>()
    val skip = mutableListOf<String>()

    val socket = Socket()
    socket.connect(InetSocketAddress(host, port), 5000)
    // 823 (APP_HELLO) reply can take 2-4s on real gimbal; a 1500ms read
    // window was classifying it as "no immediate response / push-mode"
    // and creating misleading evidence. 5000ms matches the in-app
    // `request()` timeout and gives the gimbal room to answer.
    val out = socket.getOutputStream()
    val `in` = socket.getInputStream()
    val parser = ResponseParser()

    fun runOne(label: String, code: Int, keyValue: Pair<String, String>? = null) {
        if (code !in SAFE_LIVE_READ_CODES && !allowUnsafeProtocol) {
            log("BLOCKED  $label (code=$code) -- not in the evidence-backed live read allowlist")
            skip += "$label (unsafe or unknown classification)"
            return
        }
        val req = if (keyValue != null) {
            commandWithSubtype(code) {
                put(keyValue.first, keyValue.second)
            }
        } else {
            commandWithSubtype(code) {}
        }
        out.write(req); out.flush()
        val startedAt = System.nanoTime()
        val bytes = drainForWindow(socket, `in`, responseWindowMs)
        val latencyMs = (System.nanoTime() - startedAt) / 1_000_000
        if (bytes.isEmpty()) {
            log("NOT TESTED  $label (code=$code latencyMs=$latencyMs) -- no matching response")
            skip += label
            return
        }
        val (frames, _) = parser.parse(bytes)
        if (frames.isEmpty()) {
            log("FAIL  $label (code=$code) -- unparsed ${bytes.size}B: ${String(bytes, Charsets.US_ASCII).take(80)}")
            fail += "$label (unparsed)"
            return
        }
        val matching = frames.filter { it.code == code }
        if (matching.isEmpty()) {
            log("FAIL  $label (code=$code latencyMs=$latencyMs) -- ${frames.size} unrelated push frame(s)")
            fail += "$label (no correlated response)"
            return
        }
        val summaries = matching.joinToString(" | ") { f ->
            "code=${f.code} ${f.fields.entries.joinToString(" ") { "${it.key}=${it.value}" }}"
        }
        log("PASS  $label (req=$code latencyMs=$latencyMs) -- $summaries")
        pass += label
    }

    try {
        // 1. BURST_PRE_CAMERA
        log("\n== 1. BURST_PRE_CAMERA (every control-panel refresh) ==")
        for ((i, item) in CommandTable.BURST_PRE_CAMERA.withIndex()) {
            runOne("burst.${i}_${item.code}", item.code)
        }

        // 2. Camera info burst
        log("\n== 2. Legacy inferred camera burst ==")
        if (allowUnverifiedCamera) {
            for (code in CommandTable.BURST_CAMERA_CODES) runOne("cam.$code", code)
        } else {
            log("BLOCKED  inferred camera burst -- set ALLOW_UNVERIFIED_CAMERA=1 only on an isolated test target")
            skip += "inferred camera burst (unsafe mapping)"
        }

        // 3. Push stream codes (polling loop)
        log("\n== 3. Push stream (polling loop) ==")
        for (code in listOf(
            Codes.PUSH_MODE_STATE,
            Codes.PUSH_ROTATE_VECTOR,
            Codes.BATTERY_STATUS,
            Codes.BATTERY_DETAIL,
            // 266 is WB config on live firmware (#90), not a push code.
            // It is exercised only via the gated camera-info burst below.
        )) {
            runOne("push.$code", code)
        }
        if (allowCapture) {
            val capture = CommandBuilder(Codes.CAM_CAPTURE, Codes.CAM_CAPTURE_SUBTYPE)
                .putRaw(Codes.CAM_CAPTURE_PAYLOAD)
                .build()
            out.write(capture); out.flush()
            log("NOT TESTED  capture.${Codes.CAM_CAPTURE} -- shutter sent; final file-ready validation is not implemented")
            skip += "capture (final completion unverified)"
        } else {
            log("BLOCKED  capture.${Codes.CAM_CAPTURE} -- set ALLOW_CAPTURE=1 for an explicit shutter opt-in")
            skip += "capture (ALLOW_CAPTURE=0)"
        }

        // 4. File/SD reads
        log("\n== 4. File/SD reads ==")
        for (code in listOf(
            Codes.FILE_LIST,
            Codes.FILE_SD_STATUS,
            Codes.FILE_INFO,
            Codes.FILE_THUMB_LIST,
            Codes.FILE_LIST_BY_DATE,
            Codes.FILE_QUOTA,
            Codes.FILE_PAGINATE,
        )) {
            runOne("file.$code", code)
        }

        // 5. System / device
        log("\n== 5. System / device ==")
        runOne("sys.${Codes.SYS_VERSION}", Codes.SYS_VERSION)
        runOne("sys.${Codes.SYS_SERIAL}", Codes.SYS_SERIAL)
        runOne("sys.${Codes.SYS_TIME}", Codes.SYS_TIME)
        runOne("sys.${Codes.SYS_TIMEZONE}", Codes.SYS_TIMEZONE)
        runOne("sys.${Codes.SYS_LANGUAGE}", Codes.SYS_LANGUAGE)
        runOne("sys.${Codes.DEVICE_INFO}", Codes.DEVICE_INFO)
        runOne("sys.${Codes.GET_TEMPERATURE}", Codes.GET_TEMPERATURE)
        runOne("sys.${Codes.STATE_DUMP}", Codes.STATE_DUMP)
        runOne("sys.${Codes.SP_TEST}", Codes.SP_TEST)

        // 6. Wi-Fi
        log("\n== 6. Wi-Fi ==")
        // 799 was `WIFI_BAND`; PR-3 audit reclassifies it to GET_CELLULAR_STATE
        // (decompile: SP_GET_CELLULAR_STATE). Smoke still probes it.
        runOne("cell.${Codes.GET_CELLULAR_STATE}", Codes.GET_CELLULAR_STATE)
        runOne("wifi.${Codes.WIFI_SCAN}", Codes.WIFI_SCAN)
        runOne("wifi.${Codes.WIFI_LIST}", Codes.WIFI_LIST)
        runOne("wifi.${Codes.GET_WIFI_BAND}", Codes.GET_WIFI_BAND)
        runOne("wifi.${Codes.WIFI_STATUS}", Codes.WIFI_STATUS)
        runOne("wifi.${Codes.WIFI_RSSI}", Codes.WIFI_RSSI)

        // 7. OMS / dither / limits / autoLevel / settling
        log("\n== 7. OMS / dither / limits / autoLevel / settling ==")
        runOne("oms.${Codes.OMS_RUN_STATE}", Codes.OMS_RUN_STATE)
        runOne("oms.${Codes.OMS_TASK_LIST}", Codes.OMS_TASK_LIST)
        runOne("sys.${Codes.GET_DITHER_STATE}", Codes.GET_DITHER_STATE)
        runOne("sys.${Codes.GET_LIMIT_STATE}", Codes.GET_LIMIT_STATE)
        runOne("sys.${Codes.GET_AUTO_LEVEL_EN}", Codes.GET_AUTO_LEVEL_EN)
        runOne("sys.${Codes.GET_SETTLING_TIME}", Codes.GET_SETTLING_TIME)
        runOne("sys.${Codes.GET_TILT_STATE}", Codes.GET_TILT_STATE)

        // 8. Handshake / app
        log("\n== 8. Handshake / app ==")
        runOne("app.${Codes.APP_PASSWORD_INFO}", Codes.APP_PASSWORD_INFO)
        runOne("app.${Codes.APP_PING}", Codes.APP_PING)
        runOne("app.${Codes.APP_HELLO}", Codes.APP_HELLO)
        runOne("app.${Codes.GET_GIMBAL_POS}", Codes.GET_GIMBAL_POS)
        runOne("app.${Codes.EX_AXIS_STA}", Codes.EX_AXIS_STA)

        // 9. Camera info
        log("\n== 9. Camera info ==")
        runOne("cam-info.${Codes.CAM_INFO}", Codes.CAM_INFO)
        runOne("cam-info.${Codes.CAM_FOCUS}", Codes.CAM_FOCUS)
        if (allowUnverifiedCamera) {
            runOne("cam-info.${Codes.CAM_GET_ISO}", Codes.CAM_GET_ISO)
            runOne("cam-info.${Codes.CAM_GET_WB}", Codes.CAM_GET_WB)
            runOne("cam-info.${Codes.CAM_GET_FNUM}", Codes.CAM_GET_FNUM)
            runOne("cam-info.${Codes.CAM_GET_EV}", Codes.CAM_GET_EV)
            runOne("cam-info.${Codes.CAM_GET_FOCUS}", Codes.CAM_GET_FOCUS)
            runOne("cam-info.${Codes.CAM_GET_IMG_SIZE}", Codes.CAM_GET_IMG_SIZE)
            runOne("cam-info.${Codes.CAM_GET_IMG_FMT}", Codes.CAM_GET_IMG_FMT)
            runOne("cam-info.${Codes.CAM_GET_COLOR}", Codes.CAM_GET_COLOR)
            runOne("cam-info.${Codes.CAM_GET_SHUTTER}", Codes.CAM_GET_SHUTTER)
            runOne("cam-info.${Codes.CAM_GET_CAPTURE_MODE}", Codes.CAM_GET_CAPTURE_MODE)
        } else {
            log("BLOCKED  inferred camera parameter queries -- unsafe mapping")
            skip += "camera parameter queries (unsafe mapping)"
        }

        // 10. Camera setters — DESTRUCTIVE only
        log("\n== 10. Camera setters (DESTRUCTIVE=$destructive) ==")
        if (!destructive || !allowUnverifiedCamera) {
            log("BLOCKED  camera setters -- require DESTRUCTIVE=1 and ALLOW_UNVERIFIED_CAMERA=1")
            skip += "camera setters (explicit gates missing)"
        } else {
            val setters = listOf(
                "set.iso" to Codes.CAM_SET_ISO,
                "set.wb" to Codes.CAM_SET_WB,
                "set.fnum" to Codes.CAM_SET_FNUM,
                "set.ev" to Codes.CAM_SET_EV,
                "set.focus" to Codes.CAM_SET_FOCUS,
                "set.imgSize" to Codes.CAM_SET_IMG_SIZE,
                "set.imgFmt" to Codes.CAM_SET_IMG_FMT,
                "set.color" to Codes.CAM_SET_COLOR,
                "set.shutter" to Codes.CAM_SET_SHUTTER,
                "set.captureMode" to Codes.CAM_SET_CAPTURE_MODE,
            )
            for ((label, code) in setters) {
                runOne(label, code)
            }
        }

        // 11. Blocked — never
        log("\n== 11. Blocked operations (always skipped) ==")
        for (code in listOf(
            Codes.SYS_REBOOT,
            Codes.SYS_SHUTDOWN,
            Codes.FILE_SD_FORMAT,
            Codes.SYS_FW_UPGRADE,
            Codes.CALIBRATE_START,
        )) {
            log("SKIP  blocked code=$code -- never")
            skip += "blocked $code"
        }
    } finally {
        runCatching { socket.close() }
    }

    log("\n========================================")
    log("PASS=${pass.size}  FAIL=${fail.size}  SKIP=${skip.size}")
    if (fail.isNotEmpty()) {
        log("\nFailures:")
        fail.forEach { log("  - $it") }
    }
    if (skip.isNotEmpty()) {
        log("\nSkipped:")
        skip.forEach { log("  - $it") }
    }
    if (fail.isEmpty()) log("\nAll exercised tests PASSED.")
}

/** Codes with direct evidence that an empty request is observational only. */
internal val SAFE_LIVE_READ_CODES: Set<Int> = buildSet {
    addAll(CommandTable.BURST_PRE_CAMERA.map { it.code })
    addAll(
        listOf(
            Codes.PUSH_MODE_STATE,
            Codes.GET_GIMBAL_POS,
            Codes.GET_TEMPERATURE,
            Codes.BATTERY_STATUS,
            Codes.BATTERY_DETAIL,
            Codes.FILE_SD_STATUS,
            Codes.DEVICE_INFO,
            Codes.CAM_INFO,
            // 266 excluded: WB config read, not a safe observational poll (#90).
            Codes.CAM_LIVEVIEW_GET,
            Codes.GET_DITHER_STATE,
            Codes.GET_LIMIT_STATE,
            Codes.GET_SETTLING_TIME,
            Codes.GET_AUTO_LEVEL_EN,
            Codes.GET_TILT_STATE,
        )
    )
}
