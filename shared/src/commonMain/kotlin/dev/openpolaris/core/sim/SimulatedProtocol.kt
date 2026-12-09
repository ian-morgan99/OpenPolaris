@file:Suppress("DEPRECATION")

package dev.openpolaris.core.sim

import dev.openpolaris.core.io.Utf8
import dev.openpolaris.core.protocol.Codes
import dev.openpolaris.core.protocol.EMPTY_CONTENT
import dev.openpolaris.core.protocol.ResponseParser
import dev.openpolaris.core.protocol.REQUEST_TYPE

/**
 * Pure protocol-level simulator for the Polaris gimbal.
 *
 * The same logic backs two runners:
 *  - the in-process [dev.openpolaris.core.sim.SimulatedMount] (no networking)
 *  - the standalone `tools/stub-server` TCP server (the mobile app can talk to it
 *    over WiFi as a stand-in for the real mount, so the protocol path can be
 *    exercised without a physical gimbal)
 *
 * The simulator is intentionally side-effect free with respect to threading: a
 * single instance should be confined to one coroutine / thread per concurrent
 * caller. The TCP server runs each client on its own thread with its own
 * instance to keep state isolated between sessions.
 *
 * Code coverage is driven by [Codes]. Anything not explicitly handled returns
 * a generic `1&<code>&2&ret:0;#` ack so new commands round-trip cleanly
 * against the stub during development.
 */
class SimulatedProtocol {

    // ---- gimbal state --------------------------------------------------------
    var tracking = false
    var halfSpeed = false
    var ahrs = true
    var yaw = 0f
    var pitch = 0f
    var roll = 0f

    // ---- camera (indices into the firmware-sorted option lists) ---------------
    var isoIndex = 5
    var wbIndex = 2
    var fNumIndex = 3
    var evIndex = 4
    var focusIndex = 0
    var imgSizeIndex = 0
    var imgFmtIndex = 0
    var colorIndex = 0
    var shutterIndex = 0
    var captureModeIndex = 0
    var liveview = false
    var cameraControlMode = 1
    var cameraExposureTime = 1250
    var cameraIntervalType = 1

    // ---- misc knobs -----------------------------------------------------------
    var tiltState = 0
    var ditherState = 0
    var ditherEnabled = false
    var limitState = 0
    var autoLevelEnabled = false
    /** Cached tilt pose used to answer GET_TILT_STATE (537). The real
     *  firmware mirrors the latest 538 push; the simulator does the same
     *  so the typed parser (`TiltCodec.parse`) gets the documented
     *  `pitch:X;roll:Y;` envelope rather than the legacy `state:N`. */
    var tiltPitchDeg = 0.0
    var tiltRollDeg = 0.0
    var settlingTime = 5
    var buzzer = true
    var led = true
    var wifiBand = 0
    var omsRunning = false
    var omsTaskCount = 0
    /** OMS scheduler task table (id, state, name). The first record is the
     *  default seeded list — exactly what the simulator returns for code 825. */
    val omsTasks: MutableList<SimTask> = mutableListOf(
        SimTask(0, 0, "Slew"),
        SimTask(1, 1, "Pan"),
    )
    var gimbalRtcMillis: Long = 1_700_000_000_000L
    var fwVersion = "1.0.0"
    var serial = "POL-SIM-0001"
    var passwordRequired = false
    var token = "0"
    var pingCounter = 0

    // ---- live-captured codes (firmware 6.0.0.54 baseline) --------------------
    /** Synthetic hex IMU/temperature frame — see live capture 2026-08-30. */
    var temperatureHex = "509ca361e0000275a"
    /** Whether the stub currently reports a camera attached (286). */
    var cameraAttached = false
    /** 287 secrets — base64 inside the real wire. */
    var gimbalPasswordB64 = "MTIzNA=="
    var securityAnswerB64 = "Q2hyaXN0b3BoZXI="
    var securityQIndex = 3
    /** 287 state-dump security question text (gimbal renders this on the screen). */
    var securityQuestionText = "What is your name?"

    // ---- file system ----------------------------------------------------------
    var fileCount = 12
    var sdStatus = 0   // 0 = present, 1 = formatting, 2 = error
    var fwUpgradeState = 0
    var fwUpgradeProgress = 0
    val files: MutableList<SimFile> = mutableListOf(
        SimFile(1, "DSC_0001.JPG", 0, 0),
        SimFile(2, "DSC_0002.JPG", 0, 0),
        SimFile(3, "DSC_0003.RAW", 0, 0),
    )

    /**
     * Process a single inbound frame and return zero or more response frames
     * (ASCII bytes already terminated with `#`).
     *
     * Returns an empty list for fire-and-forget commands that the firmware
     * does not acknowledge. Each returned byte array is one complete on-wire
     * response, including the trailing `#`, ready to write to the socket as-is.
     */
    fun handle(code: Int, fields: Map<String, String>, subtype: Int = REQUEST_TYPE): List<ByteArray> {
        val out = ArrayList<ByteArray>(1)
        when (code) {
            // ---- gimbal push / poll ----------------------------------------
            Codes.PUSH_MODE_STATE -> out += response(
                "1&${Codes.PUSH_MODE_STATE}&2&" +
                    "mode:${if (tracking) 2 else 0};battery:76;charge:0;" +
                    "track:${if (tracking) 1 else 0};halfSpeed:${if (halfSpeed) 0 else 1};" +
                    "ahrs:${if (ahrs) 1 else 0};#"
            )
            Codes.GET_GIMBAL_POS -> {
                if (tracking) yaw = ((yaw + 0.05f) % 360f + 360f) % 360f
                out += response(
                    "1&${Codes.GET_GIMBAL_POS}&2&yaw:$yaw;pitch:$pitch;roll:$roll;#"
                )
            }
            Codes.PUSH_ROTATE_VECTOR -> out += response(
                "1&${Codes.PUSH_ROTATE_VECTOR}&2&yaw:$yaw;pitch:$pitch;roll:$roll;#"
            )

            // ---- tracking / jog --------------------------------------------
            Codes.SET_TRACK_AU_STATE -> tracking = fields["state"] == "1"
            Codes.SET_TRACK_HALF_SPEED -> halfSpeed = fields["halfSpeed"] == "0" // inverted quirk
            Codes.SET_AHRS_STATE -> ahrs = fields["state"] == "1"

            // ---- slewing / goto --------------------------------------------
            Codes.SET_GOTO_AU_STATE -> {
                val state = fields["state"]
                if (state == "0") {
                    // cancel — no echo
                } else {
                    val az = fields["az"]?.toFloatOrNull()
                    val alt = fields["alt"]?.toFloatOrNull()
                    if (az != null) yaw = az
                    if (alt != null) pitch = alt
                    out += response("1&${Codes.SET_GOTO_AU_STATE}&2&result:ok;#")
                }
            }
            Codes.POS_RESET -> {
                yaw = 0f; pitch = 0f; roll = 0f
                out += response("1&${Codes.POS_RESET}&2&ret:0;#")
            }
            Codes.EX_AXIS_STA -> out += response(
                "1&${Codes.EX_AXIS_STA}&2&state:0;angle:0.0;#"
            )
            Codes.SET_SETTLING_TIME -> {
                settlingTime = fields["time"]?.toIntOrNull() ?: settlingTime
            }

            // ---- jog --------------------------------------------------------
            Codes.GIMBAL_HADJ_SPEED, Codes.GIMBAL_VADJ_SPEED,
            Codes.GIMBAL_HADJ_ANGLE, Codes.GIMBAL_VADJ_ANGLE,
            Codes.GIMBAL_RADJ_SPEED, Codes.GIMBAL_RADJ_ANGLE -> {
                val t = fields["time"]?.toIntOrNull() ?: 0
                when (code) {
                    Codes.GIMBAL_HADJ_SPEED, Codes.GIMBAL_HADJ_ANGLE ->
                        yaw = ((yaw + t * 0.01f) % 360f + 360f) % 360f
                    Codes.GIMBAL_VADJ_SPEED, Codes.GIMBAL_VADJ_ANGLE ->
                        pitch = (pitch + t * 0.01f)
                    Codes.GIMBAL_RADJ_SPEED, Codes.GIMBAL_RADJ_ANGLE ->
                        roll = ((roll + t * 0.01f) + 360f) % 360f
                }
            }

            // ---- calibration / star alignment -------------------------------
            Codes.CALIBRATE_START -> {
                val step = fields["step"]?.toIntOrNull() ?: 0
                when (step) {
                    1 -> out += response("1&${Codes.CALIBRATE_START}&2&result:ok;#")
                    2 -> out += response(
                        "1&${Codes.CALIBRATE_START}&2&yaw:${fields["yaw"]};" +
                            "pitch:${fields["pitch"]};err:0;#"
                    )
                    else -> out += response("1&${Codes.CALIBRATE_START}&2&ret:0;#")
                }
            }
            Codes.YAW_KEY, Codes.PITCH_KEY, Codes.ROLL_KEY -> {
                out += response("1&$code&2&ret:0;#")
            }
            Codes.SET_GIMBAL_POS -> {
                val az = fields["az"]?.toFloatOrNull() ?: yaw
                val alt = fields["alt"]?.toFloatOrNull() ?: pitch
                yaw = az; pitch = alt
                out += response("1&${Codes.SET_GIMBAL_POS}&2&ret:0;#")
            }
            Codes.GET_TILT_STATE, Codes.SET_TILT_STATE,
            Codes.GET_DITHER_STATE, Codes.SET_DITHER_STATE -> {
                when (code) {
                    Codes.GET_TILT_STATE -> {
                        // Mirror the 538 push envelope so TiltCodec.parse can
                        // round-trip the value (see PROTOCOL.md §3.4). The
                        // `state` field is included for backward-compat with
                        // tests/parsers that still read it as a fallback.
                        out += response("1&$code&2&pitch:$tiltPitchDeg;roll:$tiltRollDeg;state:$tiltState;#")
                    }
                    Codes.SET_TILT_STATE -> {
                        fields["state"]?.toIntOrNull()?.let { tiltState = it }
                        out += response("1&$code&2&state:$tiltState;#")
                    }
                    Codes.GET_DITHER_STATE -> {
                        out += response("1&$code&2&state:$ditherState;#")
                    }
                    Codes.SET_DITHER_STATE -> {
                        fields["state"]?.toIntOrNull()?.let { ditherState = it }
                        out += response("1&$code&2&state:$ditherState;#")
                    }
                }
            }
            // LIMITS_GET is UNVERIFIED — the typed parser (CommandTable.LIMITS_GET)
            // expects `limit:N` (mirroring the SET payload format), but the
            // legacy simulator used `state:N`. Emit BOTH so the typed parser
            // succeeds and any consumer still reading `state` keeps working.
            // Revist when live capture is available.
            Codes.GET_LIMIT_STATE -> out += response(
                "1&${Codes.GET_LIMIT_STATE}&2&limit:$limitState;state:$limitState;#"
            )
            Codes.SET_LIMIT_STATE -> {
                // Read the typed `limit` field first; fall back to the
                // legacy `state` key for any caller still using it. The
                // typed parser (CommandTable.LIMITS_SET) emits `limit`
                // per PROTOCOL.md §3.4, and SimulatedProtocolTest pins
                // the round-trip via the `limit` key.
                val incoming = fields["limit"]?.toIntOrNull()
                    ?: fields["state"]?.toIntOrNull()
                if (incoming != null) limitState = incoming
                out += response("1&${Codes.SET_LIMIT_STATE}&2&limit:$limitState;state:$limitState;#")
            }
            Codes.GET_SETTLING_TIME -> out += response(
                "1&${Codes.GET_SETTLING_TIME}&2&time:$settlingTime;#"
            )
            Codes.GET_AUTO_LEVEL_EN -> out += response(
                "1&${Codes.GET_AUTO_LEVEL_EN}&2&en:${if (autoLevelEnabled) 1 else 0};#"
            )
            Codes.SET_AUTO_LEVEL_EN -> {
                autoLevelEnabled = fields["en"] == "1"
                out += response(
                    "1&${Codes.SET_AUTO_LEVEL_EN}&2&en:${if (autoLevelEnabled) 1 else 0};#"
                )
            }
            Codes.SET_AUTO_LEVEL_STATE -> {
                out += response("1&${Codes.SET_AUTO_LEVEL_STATE}&2&ret:0;#")
            }

            // ---- camera parameters (UNVERIFIED) -----------------------------
            Codes.CAM_GET_ISO -> out += response("1&${Codes.CAM_GET_ISO}&2&iso:$isoIndex;ret:0;#")
            Codes.CAM_SET_ISO -> { isoIndex = fields["iso"]?.toIntOrNull() ?: isoIndex }
            Codes.CAM_GET_WB -> out += response("1&${Codes.CAM_GET_WB}&2&wb:$wbIndex;ret:0;#")
            Codes.CAM_SET_WB -> { wbIndex = fields["wb"]?.toIntOrNull() ?: wbIndex }
            Codes.CAM_GET_FNUM -> out += response("1&${Codes.CAM_GET_FNUM}&2&fNum:$fNumIndex;ret:0;#")
            Codes.CAM_SET_FNUM -> { fNumIndex = fields["fNum"]?.toIntOrNull() ?: fNumIndex }
            Codes.CAM_GET_EV -> if (subtype == Codes.CAM_CAPTURE_SUBTYPE) {
                out += response("1&${Codes.CAM_CAPTURE}&2&state:1;bulb:0;c:-1;#")
            } else {
                out += response("1&${Codes.CAM_GET_EV}&2&ev:$evIndex;ret:0;#")
            }
            Codes.CAM_SET_EV -> { evIndex = fields["ev"]?.toIntOrNull() ?: evIndex }
            Codes.CAM_GET_FOCUS -> out += response("1&${Codes.CAM_GET_FOCUS}&2&focus:$focusIndex;ret:0;#")
            Codes.CAM_SET_FOCUS -> { focusIndex = fields["focus"]?.toIntOrNull() ?: focusIndex }
            Codes.CAM_GET_IMG_SIZE -> out += response("1&${Codes.CAM_GET_IMG_SIZE}&2&imgSize:$imgSizeIndex;ret:0;#")
            Codes.CAM_SET_IMG_SIZE -> { imgSizeIndex = fields["imgSize"]?.toIntOrNull() ?: imgSizeIndex }
            Codes.CAM_GET_IMG_FMT -> out += response("1&${Codes.CAM_GET_IMG_FMT}&2&imgFmt:$imgFmtIndex;ret:0;#")
            Codes.CAM_SET_IMG_FMT -> { imgFmtIndex = fields["imgFmt"]?.toIntOrNull() ?: imgFmtIndex }
            Codes.CAM_GET_COLOR -> out += response("1&${Codes.CAM_GET_COLOR}&2&color:$colorIndex;ret:0;#")
            Codes.CAM_SET_COLOR -> { colorIndex = fields["color"]?.toIntOrNull() ?: colorIndex }
            Codes.CAM_GET_SHUTTER -> out += response("1&${Codes.CAM_GET_SHUTTER}&2&shutter:$shutterIndex;ret:0;#")
            Codes.CAM_SET_SHUTTER -> { shutterIndex = fields["shutter"]?.toIntOrNull() ?: shutterIndex }
            Codes.CAM_GET_CAPTURE_MODE -> out += response("1&${Codes.CAM_GET_CAPTURE_MODE}&2&captureMode:$captureModeIndex;ret:0;#")
            Codes.CAM_SET_CAPTURE_MODE -> { captureModeIndex = fields["captureMode"]?.toIntOrNull() ?: captureModeIndex }
            // 266 is WB config on live firmware (issue #90), not capture
            // state. The simulator answers with the real WB-info shape so
            // tests cannot mistake it for a capture lifecycle poll.
            Codes.CAM_GET_STATE -> out += response(
                "1&${Codes.CAM_GET_STATE}&2&RD:1;V:0;R:Automatic,Daylight,Cloudy,Shade;#"
            )
            Codes.CAM_LIVEVIEW_SET -> {
                // `state:1;` to start, `state:0;` to stop.
                liveview = (fields["state"]?.toIntOrNull() ?: 0) != 0
                out += response("1&${Codes.CAM_LIVEVIEW_SET}&2&ret:0;#")
            }
            Codes.CAM_LIVEVIEW_GET -> out += response(
                "1&${Codes.CAM_LIVEVIEW_GET}&2&state:${if (liveview) 1 else 0};#"
            )

            // ---- file / SD management --------------------------------------
            Codes.FILE_LIST -> {
                val type = fields["type"]?.toIntOrNull() ?: 0
                val page = fields["page"]?.toIntOrNull() ?: 0
                val body = files.joinToString("") { f ->
                    "id:${f.id};name:${f.name};prot:${f.prot};"
                }
                out += response(
                    "1&${Codes.FILE_LIST}&2&type:$type;page:$page;count:$fileCount;${body}#"
                )
            }
            Codes.FILE_DELETE -> {
                val id = fields["id"]?.toIntOrNull()
                if (id != null) {
                    files.removeAll { it.id == id }
                    fileCount = files.size
                }
                out += response("1&${Codes.FILE_DELETE}&2&ret:0;#")
            }
            Codes.FILE_DOWNLOAD_START -> out += response(
                "1&${Codes.FILE_DOWNLOAD_START}&2&size:0;ret:0;#"
            )
            Codes.FILE_DOWNLOAD_DATA, Codes.FILE_DOWNLOAD_END -> Unit
            Codes.FILE_SD_STATUS -> out += response(
                "1&${Codes.FILE_SD_STATUS}&2&state:$sdStatus;total:30000;free:24000;#"
            )
            Codes.FILE_SD_FORMAT -> {
                sdStatus = 1
                out += response("1&${Codes.FILE_SD_FORMAT}&2&ret:0;#")
            }
            Codes.FILE_SET_TYPE -> out += response("1&${Codes.FILE_SET_TYPE}&2&ret:0;#")
            Codes.FILE_RENAME -> {
                val id = fields["id"]?.toIntOrNull()
                val name = fields["name"]
                if (id != null && name != null) {
                    files.firstOrNull { it.id == id }?.let { it.name = name }
                }
                out += response("1&${Codes.FILE_RENAME}&2&ret:0;#")
            }
            Codes.FILE_THUMB -> out += response("1&${Codes.FILE_THUMB}&2&ret:0;#")
            Codes.FILE_THUMB_LIST -> out += response("1&${Codes.FILE_THUMB_LIST}&2&ret:0;#")
            Codes.FILE_INFO -> out += response(
                "1&${Codes.FILE_INFO}&2&id:${fields["id"]};name:n;size:0;#"
            )
            Codes.FILE_UPLOAD_FW -> out += response("1&${Codes.FILE_UPLOAD_FW}&2&ret:0;#")
            Codes.FILE_BACKUP, Codes.FILE_RESTORE -> out += response("1&$code&2&ret:0;#")
            Codes.FILE_CAM_LIST -> out += response("1&${Codes.FILE_CAM_LIST}&2&ret:0;#")
            Codes.FILE_LIST_BY_DATE -> out += response("1&${Codes.FILE_LIST_BY_DATE}&2&ret:0;#")
            Codes.FILE_DELETE_ALL -> {
                files.clear(); fileCount = 0
                out += response("1&${Codes.FILE_DELETE_ALL}&2&ret:0;#")
            }
            Codes.FILE_PROTECT, Codes.FILE_UNPROTECT -> {
                val id = fields["id"]?.toIntOrNull()
                val prot = fields["prot"]?.toIntOrNull() ?: 1
                if (id != null) {
                    files.firstOrNull { it.id == id }?.let { it.prot = prot }
                }
                out += response("1&$code&2&ret:0;#")
            }
            Codes.FILE_QUOTA -> out += response(
                "1&${Codes.FILE_QUOTA}&2&total:30000;free:24000;used:6000;#"
            )
            Codes.FILE_PAGINATE -> out += response("1&${Codes.FILE_PAGINATE}&2&ret:0;#")
            Codes.FILE_UPLOAD_CHUNK, Codes.FILE_UPLOAD_END -> Unit
            Codes.FILE_CAM_RAW -> out += response("1&${Codes.FILE_CAM_RAW}&2&ret:0;#")
            Codes.FILE_SCAN_COMPLETE -> out += response("1&${Codes.FILE_SCAN_COMPLETE}&2&ret:0;#")

            // ---- battery ----------------------------------------------------
            Codes.BATTERY_STATUS -> out += response(
                "1&${Codes.BATTERY_STATUS}&2&level:76;charge:0;vol:7400;#"
            )
            Codes.BATTERY_DETAIL -> out += response(
                "1&${Codes.BATTERY_DETAIL}&2&level:76;temp:25;cycle:42;health:98;#"
            )

            // ---- WiFi / system ---------------------------------------------
            // 799 was WIFI_BAND; PR-3 audit reclassifies to GET_CELLULAR_STATE
            // (decompile: SP_GET_CELLULAR_STATE). No live-captured response
            // shape — stub emits a clear "unknown" marker so probes can detect
            // the reclassification in CI.
            Codes.GET_CELLULAR_STATE -> out += response(
                "1&${Codes.GET_CELLULAR_STATE}&2&ret:-1;note:sim-unknown;#"
            )
            Codes.GET_WIFI_BAND -> out += response(
                "1&${Codes.GET_WIFI_BAND}&2&band:$wifiBand;#"
            )
            Codes.SET_WIFI_BAND -> {
                wifiBand = fields["band"]?.toIntOrNull() ?: wifiBand
                out += response("1&${Codes.SET_WIFI_BAND}&2&ret:0;#")
            }
            Codes.WIFI_SCAN -> out += response("1&${Codes.WIFI_SCAN}&2&ret:0;#")
            Codes.WIFI_LIST -> out += response(
                "1&${Codes.WIFI_LIST}&2&n:1;ssid:polaris_d13e86;rssi:-42;sec:0;#"
            )
            Codes.WIFI_CONNECT -> out += response("1&${Codes.WIFI_CONNECT}&2&ret:0;#")
            Codes.WIFI_DISCONNECT -> out += response("1&${Codes.WIFI_DISCONNECT}&2&ret:0;#")
            Codes.WIFI_STATUS -> out += response(
                "1&${Codes.WIFI_STATUS}&2&state:1;ip:192.168.0.1;#"
            )
            Codes.WIFI_RSSI -> out += response("1&${Codes.WIFI_RSSI}&2&rssi:-42;#")
            Codes.SYS_VERSION -> out += response(
                "1&${Codes.SYS_VERSION}&2&ver:$fwVersion;hw:1;#"
            )
            Codes.SYS_SERIAL -> out += response(
                "1&${Codes.SYS_SERIAL}&2&sn:$serial;#"
            )
            Codes.SYS_FW_UPGRADE -> {
                fwUpgradeState = fields["state"]?.toIntOrNull() ?: fwUpgradeState
                out += response("1&${Codes.SYS_FW_UPGRADE}&2&state:$fwUpgradeState;#")
            }
            Codes.SYS_FW_PROGRESS -> out += response(
                "1&${Codes.SYS_FW_PROGRESS}&2&p:$fwUpgradeProgress;#"
            )
            Codes.SYS_REBOOT, Codes.SYS_SHUTDOWN -> out += response("1&$code&2&ret:0;#")
            Codes.SYS_TIME -> {
                val t = fields["time"]?.toLongOrNull()
                if (t != null) gimbalRtcMillis = t
                out += response("1&${Codes.SYS_TIME}&2&time:$gimbalRtcMillis;#")
            }
            Codes.SYS_TIMEZONE -> out += response("1&${Codes.SYS_TIMEZONE}&2&tz:${fields["tz"]};#")
            Codes.SYS_LANGUAGE -> out += response("1&${Codes.SYS_LANGUAGE}&2&lang:${fields["lang"]};#")
            Codes.SYS_BUZZER -> {
                buzzer = fields["en"] == "1"
                out += response("1&${Codes.SYS_BUZZER}&2&ret:0;#")
            }
            Codes.SYS_LED -> {
                led = fields["en"] == "1"
                out += response("1&${Codes.SYS_LED}&2&ret:0;#")
            }
            Codes.SYS_LOG -> out += response("1&${Codes.SYS_LOG}&2&ret:0;#")

            // ---- OMS ---------------------------------------------------------
            Codes.OMS_RUN_STATE -> out += response(
                "1&${Codes.OMS_RUN_STATE}&2&running:${if (omsRunning) 1 else 0};" +
                    "tasks:$omsTaskCount;err:0;#"
            )
            Codes.OMS_TASK_LIST -> {
                // Format mirrors a real GET response: count first, then one
                // "id:N;state:N;name:X;" record per task. Parser relies on
                // `id:` never appearing inside a name.
                val sb = StringBuilder()
                sb.append("count:").append(omsTasks.size).append(';')
                for (t in omsTasks) {
                    sb.append("id:").append(t.id).append(';')
                    sb.append("state:").append(t.state).append(';')
                    sb.append("name:").append(t.name).append(';')
                }
                out += response("1&${Codes.OMS_TASK_LIST}&2&${sb}#")
            }

            // ---- handshake / token -----------------------------------------
            Codes.APP_PASSWORD_INFO -> out += response(
                "1&${Codes.APP_PASSWORD_INFO}&2&needed:${if (passwordRequired) 1 else 0};#"
            )
            Codes.APP_TOKEN -> {
                token = fields["token"] ?: "0"
                out += response("1&${Codes.APP_TOKEN}&2&token:$token;ret:0;#")
            }
            Codes.APP_PING -> {
                pingCounter++
                out += response("1&${Codes.APP_PING}&2&pong:$pingCounter;#")
            }
            Codes.APP_HELLO -> out += response(
                "1&${Codes.APP_HELLO}&2&app:openpolaris;ver:$fwVersion;#"
            )

            // ---- diagnostic 8-step handshake -------------------------------
            Codes.SP_TEST -> {
                val step = fields["step"]?.toIntOrNull() ?: 0
                out += response("1&${Codes.SP_TEST}&2&step:$step;ret:0;#")
            }

            // ---- live-captured codes (firmware 6.0.0.54, 2026-08-30) ------
            // 287 is a one-shot state-dump that batches whatever else the
            // gimbal wants to push; the mobile app tolerates extra blocks on
            // the same socket read. The simulator emits just the state-dump
            // block with the live-captured format: it does NOT match any
            // PolarisCMD.java symbol (the app never sends 287 — it just
            // harvests whatever the gimbal pushes). We model it as a
            // compact state snapshot.
            Codes.STATE_DUMP -> {
                out += response(
                    "1&${Codes.STATE_DUMP}&2&" +
                        "hw:1.1.1.2;sw:$fwVersion;exAxis:;sv:1;ov: ;" +
                        "password:$gimbalPasswordB64;" +
                        "securityQ:$securityQIndex;" +
                        "securityA:$securityAnswerB64;" +
                        "q:$securityQuestionText;#"
                )
            }
            Codes.DEVICE_INFO -> out += response(
                "1&${Codes.DEVICE_INFO}&2&hw:1.1.1.2;sw:$fwVersion;exAxis:;sv:1;ov: ;#"
            )
            // 525 returns Tempa<hex16> as a single token with no colon; the
            // mobile parser recovers it from the raw payload (Temperature
            // domain class). Trailing space-before-`;` is intentional in the
            // live wire format.
            Codes.GET_TEMPERATURE -> out += response(
                "1&${Codes.GET_TEMPERATURE}&2&Tempa$temperatureHex ;#"
            )
            Codes.SYS_FORMAT -> {
                if (subtype == 4) {
                    out += response("1&${Codes.BenroCamera.GET_IMG_FORMAT}&4&format:RAW;#")
                } else {
                    val fmt = fields["format"]?.toIntOrNull() ?: 0
                    out += response("1&${Codes.SYS_FORMAT}&2&format:$fmt;ret:0;#")
                }
            }
            Codes.BenroCamera.GET_CONTROL_MODE -> out += response(
                "1&${Codes.BenroCamera.GET_CONTROL_MODE}&2&mode:$cameraControlMode;#"
            )
            Codes.BenroCamera.GET_EX_TIME -> out += response(
                "1&${Codes.BenroCamera.GET_EX_TIME}&2&ExTime:$cameraExposureTime;#"
            )
            Codes.BenroCamera.GET_INTERVAL_TYPE -> out += response(
                "1&${Codes.BenroCamera.GET_INTERVAL_TYPE}&2&type:$cameraIntervalType;#"
            )
            Codes.CAM_INFO -> {
                val manu = if (cameraAttached) "sony" else "none"
                val model = if (cameraAttached) "A7" else "none"
                val state = if (cameraAttached) 0 else -5
                out += response(
                    "1&${Codes.CAM_INFO}&2&manufacturer:$manu;model:$model;" +
                        "state:$state;storage:121866;photoFormat:0;#"
                )
            }
            Codes.CAM_FOCUS -> {
                val mode = fields["mode"] ?: "0"
                val adj = fields["adj"] ?: "0"
                out += response("1&${Codes.CAM_FOCUS}&2&mode:$mode;adj:$adj;ret:-1;#")
            }
            Codes.CAM_VIDEO -> out += response(
                "1&${Codes.CAM_VIDEO}&2&ret:0;#"
            )

            // ---- default: generic ack so callers see success -------------- 
            else -> out += response("1&$code&2&ret:0;#")
        }
        return out
    }

    /** Convenience: parse a complete frame and feed it to [handle]. */
    fun handleFrame(frame: ResponseParser.Frame): List<ByteArray> = handle(frame.code, frame.fields)

    private fun response(ascii: String): ByteArray = Utf8.encodeAscii(ascii)
}

/** Lightweight file record used by the simulator's FILE_LIST reply. */
data class SimFile(
    val id: Int,
    var name: String,
    var prot: Int,
    var type: Int,
)

/** OMS scheduler task row (code 825, GET returns one per scheduled task). */
data class SimTask(
    val id: Int,
    var state: Int,
    var name: String,
)

/** Sentinel for empty payload (imported for clarity in callers). */
@Suppress("unused")
private val Empty: String = EMPTY_CONTENT
