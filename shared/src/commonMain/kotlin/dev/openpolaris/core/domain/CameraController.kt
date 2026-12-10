package dev.openpolaris.core.domain

import dev.openpolaris.core.protocol.Codes
import dev.openpolaris.core.protocol.EMPTY_CONTENT
import kotlinx.coroutines.delay

/**
 * Camera parameter control (ISO / WB / aperture / EV / capture).
 *
 * Semantics recovered from polestar_app: values are INDICES into firmware-sorted
 * option lists (SP_SetCameraIsoIndex etc.), not raw ISO/shutter numbers. The app
 * queries the list, presents it sorted, and sends the chosen index.
 *
 * The legacy ten-pair methods below remain for simulator compatibility. Physical
 * qualification uses the individually evidenced [Codes.BenroCamera] map via
 * [queryBenroInfo] and [qualifyBenroSetting].
 */
class CameraController(private val session: MountSession) {

    /** Why a dynamic camera INFO field is or is not usable. */
    enum class InfoStatus {
        VALID,
        EMPTY_OR_UNAVAILABLE,
        TIMED_OUT,
        PROTOCOL_ERROR,
        STALE,
    }

    data class Info(
        val code: Int,
        val raw: String,
        val index: Int?,
        val options: List<String> = emptyList(),
        val ready: Int? = null,
        val status: InfoStatus = InfoStatus.VALID,
        val detail: String? = null,
    )

    data class QualificationResult(
        val label: String,
        val requestedIndex: Int,
        val before: Info,
        val after: Info,
        val sent: Boolean = true,
        val error: String? = null,
        val setRaw: String? = null,
        val setRet: Int? = null,
    ) {
        val setAccepted: Boolean get() = sent && setRaw != null && setRaw != "TIMEOUT" &&
            !setRaw.startsWith("ERROR:") && (setRet == null || setRet >= 0)
        val verified: Boolean get() = setAccepted && after.index == requestedIndex
    }

    /**
     * Result of a focus jog (262) or MF adjust (311). These codes have no INFO
     * read-back pair — the stock app's parser extracts only `ret:` — so success is
     * "the camera acknowledged the jog", not "the lens moved". Hardware evidence is
     * still required before trusting actual focus movement.
     */
    data class FocusJogResult(
        val code: Int,
        /**
         * Whether the jog frame was dispatched to the wire. `true` for every
         * post-write outcome (acknowledged, timeout, or protocol error after the
         * frame left this process) and `false` only for pre-send validation
         * failures (an unobserved value rejected before writing). A movement
         * command that timed out or lost its acknowledgement still has
         * [sent] = true — recovery/retry code must not treat it as "nothing was
         * sent" and resend a possibly-active jog. See issue #77.
         */
        val sent: Boolean = true,
        /**
         * Whether the camera acknowledged the jog with an explicit `ret >= 0`.
         * This is the "did the camera accept it" signal, distinct from [sent]
         * (which only means the frame was written). A post-write timeout or
         * protocol error has [sent] = true but [accepted] = false.
         */
        val accepted: Boolean = false,
        val error: String? = null,
        val raw: String? = null,
        val ret: Int? = null,
    )

    /** Current camera parameter snapshot; null while unknown. */
    data class Params(
        val isoIndex: Int? = null,
        val wbIndex: Int? = null,
        val fNumIndex: Int? = null,
        val evIndex: Int? = null,
        val focusIndex: Int? = null,
        val imgSizeIndex: Int? = null,
        val imgFmtIndex: Int? = null,
        val colorIndex: Int? = null,
        val shutterIndex: Int? = null,
        val captureModeIndex: Int? = null,
        val isoOptions: List<String> = emptyList(),
        val wbOptions: List<String> = emptyList(),
        val fNumOptions: List<String> = emptyList(),
        val evOptions: List<String> = emptyList(),
        val shutterOptions: List<String> = emptyList(),
    )

    suspend fun queryIso(): Int? = queryIndex(Codes.CAM_GET_ISO, "iso")
    suspend fun setIso(index: Int) = session.send(Codes.CAM_SET_ISO, "iso:$index;")
    suspend fun queryWb(): Int? = queryIndex(Codes.CAM_GET_WB, "wb")
    suspend fun setWb(index: Int) = session.send(Codes.CAM_SET_WB, "wb:$index;")
    suspend fun queryFNum(): Int? = queryIndex(Codes.CAM_GET_FNUM, "fNum")
    suspend fun setFNum(index: Int) = session.send(Codes.CAM_SET_FNUM, "fNum:$index;")
    suspend fun queryEv(): Int? = queryIndex(Codes.CAM_GET_EV, "ev")
    suspend fun setEv(index: Int) = session.send(Codes.CAM_SET_EV, "ev:$index;")
    suspend fun queryFocus(): Int? = queryIndex(Codes.CAM_GET_FOCUS, "focus")
    suspend fun setFocus(index: Int) = session.send(Codes.CAM_SET_FOCUS, "focus:$index;")
    suspend fun queryImgSize(): Int? = queryIndex(Codes.CAM_GET_IMG_SIZE, "imgSize")
    suspend fun setImgSize(index: Int) = session.send(Codes.CAM_SET_IMG_SIZE, "imgSize:$index;")
    suspend fun queryImgFmt(): Int? = queryIndex(Codes.CAM_GET_IMG_FMT, "imgFmt")
    suspend fun setImgFmt(index: Int) = session.send(Codes.CAM_SET_IMG_FMT, "imgFmt:$index;")
    suspend fun queryColor(): Int? = queryIndex(Codes.CAM_GET_COLOR, "color")
    suspend fun setColor(index: Int) = session.send(Codes.CAM_SET_COLOR, "color:$index;")
    suspend fun queryShutter(): Int? = queryIndex(Codes.CAM_GET_SHUTTER, "shutter")
    suspend fun setShutter(index: Int) = session.send(Codes.CAM_SET_SHUTTER, "shutter:$index;")

    /** Rebind the mount session before a mode-dependent camera transition. */
    suspend fun rebindForModeTransition(): Boolean = session.rebind()
    suspend fun queryCaptureMode(): Int? = queryIndex(Codes.CAM_GET_CAPTURE_MODE, "captureMode")
    suspend fun setCaptureMode(index: Int) = session.send(Codes.CAM_SET_CAPTURE_MODE, "captureMode:$index;")

    /**
     * Read one dynamic INFO list with a camera-specific timeout. A timed-out
     * code is quarantined by [MountSession] for the remainder of this session:
     * the protocol has no request id, so applying a late same-code frame to a
     * later refresh would be worse than requiring reconnect recovery.
     */
    suspend fun queryBenroInfo(code: Int, key: String): Info =
        when (
            val result = session.request(
                code = code,
                timeoutMs = CAMERA_INFO_TIMEOUT_MS,
                quarantineOnTimeout = true,
            ) { it }
        ) {
            is MountSession.CmdResult.Ok -> {
                val frame = result.value
                parseBenroInfo(code, key, frame)
            }
            is MountSession.CmdResult.Timeout -> Info(
                code = code,
                raw = "TIMEOUT",
                index = null,
                status = InfoStatus.TIMED_OUT,
                detail = "no response within ${CAMERA_INFO_TIMEOUT_MS}ms",
            )
            is MountSession.CmdResult.ProtocolError -> {
                val quarantined = result.message.contains("quarantined after a timeout")
                Info(
                    code = code,
                    raw = "ERROR: ${result.message}",
                    index = null,
                    status = if (quarantined) InfoStatus.STALE else InfoStatus.PROTOCOL_ERROR,
                    detail = result.message,
                )
            }
        }

    /**
     * Outcome of a high-ISO targeting capture (issue #91). The imaging ISO
     * is always restored to the preserved value — on success, cancellation
     * and bounded failure alike. [restored] is false only when the restore
     * write itself could not be verified; the caller must surface that
     * rather than silently continuing at targeting ISO.
     */
    data class TargetingCaptureResult(
        val preservedIsoIndex: Int,
        val targetingIsoIndex: Int,
        val captureSent: Boolean,
        val restored: Boolean,
        val error: String? = null,
    )

    /**
     * Temporarily raise ISO for a targeting/framing capture, then restore
     * the imaging ISO (issue #91). Policy is bounded and explicit:
     *  - the targeting index must be inside the camera-advertised option
     *    list (no fixed ceiling is maintained app-side — requirement 1/3);
     *  - the current ISO is read first and preserved; if it cannot be read,
     *    nothing is written;
     *  - restore runs on every exit path, including capture failure;
     *  - targeting ISO is distinct from the imaging-sequence ISO
     *    (requirement 5): this helper never touches sequence state.
     *
     * [capture] performs the actual targeting exposure (injected so the
     * helper stays transport-agnostic and testable).
     */
    suspend fun captureWithTargetingIso(
        targetingIsoIndex: Int,
        capture: suspend () -> Boolean,
    ): TargetingCaptureResult {
        val before = queryBenroInfo(Codes.BenroCamera.GET_ISO_INFO, "iso")
        val preserved = before.index
        if (before.status != InfoStatus.VALID || preserved == null || before.options.isEmpty()) {
            return TargetingCaptureResult(
                preservedIsoIndex = -1,
                targetingIsoIndex = targetingIsoIndex,
                captureSent = false,
                restored = false,
                error = "current ISO unavailable (${before.status}); refusing targeting capture",
            )
        }
        if (targetingIsoIndex !in before.options.indices) {
            return TargetingCaptureResult(
                preservedIsoIndex = preserved,
                targetingIsoIndex = targetingIsoIndex,
                captureSent = false,
                restored = true,
                error = "targeting ISO index $targetingIsoIndex outside camera range ${before.options.indices}",
            )
        }
        val raise = qualifyBenroSetting(
            "ISO", Codes.BenroCamera.GET_ISO_INFO, Codes.BenroCamera.SET_ISO, "iso", targetingIsoIndex,
        )
        if (!raise.verified) {
            return TargetingCaptureResult(
                preservedIsoIndex = preserved,
                targetingIsoIndex = targetingIsoIndex,
                captureSent = false,
                restored = raise.after.index == preserved,
                error = "targeting ISO raise not verified: ${raise.error ?: raise.setRaw}",
            )
        }
        var captureSent = false
        var captureError: String? = null
        try {
            captureSent = capture()
        } catch (e: Exception) {
            captureError = e.message ?: e::class.simpleName
        }
        val restore = qualifyBenroSetting(
            "ISO", Codes.BenroCamera.GET_ISO_INFO, Codes.BenroCamera.SET_ISO, "iso", preserved,
        )
        return TargetingCaptureResult(
            preservedIsoIndex = preserved,
            targetingIsoIndex = targetingIsoIndex,
            captureSent = captureSent,
            restored = restore.verified,
            error = captureError ?: if (restore.verified) null else "ISO restore not verified",
        )
    }

    suspend fun qualifyBenroSetting(
        label: String,
        infoCode: Int,
        setCode: Int,
        key: String,
        index: Int,
    ): QualificationResult {
        val before = queryBenroInfo(infoCode, key)
        if (before.index == null || before.options.isEmpty()) {
            return QualificationResult(
                label, index, before, before, sent = false,
                error = "camera did not provide a current value and option list",
            )
        }
        if (index !in before.options.indices) {
            return QualificationResult(
                label, index, before, before, sent = false,
                error = "index $index is outside camera option range ${before.options.indices}",
            )
        }
        val setReply = session.request(
            code = setCode,
            payload = "$key:$index;",
            timeoutMs = 10_000,
            subtype = 1,
        ) { it }
        val (setRaw, setRet) = when (setReply) {
            is MountSession.CmdResult.Ok -> setReply.value.raw.orEmpty() to setReply.value.int("ret")
            is MountSession.CmdResult.Timeout -> "TIMEOUT" to null
            is MountSession.CmdResult.ProtocolError -> "ERROR: ${setReply.message}" to null
        }
        delay(150)
        val after = queryBenroInfo(infoCode, key)
        return QualificationResult(label, index, before, after, setRaw = setRaw, setRet = setRet)
    }

    /**
     * Focus jog (262), derived from the Benro Connect APK contract:
     * `mod:<m>;f:<s>;` with subtype 1. The stock app repeats this every 300 ms
     * while a focus-speed button is held and sends `mod:0;f:0;` to stop.
     * Speed values observed at call sites: left fast/middle/slow = 6/5/4,
     * right fast/middle/slow = 2/1/0 (mod 1 while moving).
     */
    suspend fun jogFocus(mod: Int, speed: Int): FocusJogResult {
        val valid = (mod == 0 && speed == 0) || (mod == 1 && speed in FOCUS_JOG_SPEEDS)
        if (!valid) return FocusJogResult(
            code = Codes.BenroCamera.SET_FOCUS,
            sent = false,
            error = "Unsupported focus jog mod=$mod speed=$speed",
        )
        return sendBenroJog(Codes.BenroCamera.SET_FOCUS, "mod:$mod;f:$speed;")
    }

    /**
     * Manual-focus adjust inside focus-track mode (311), derived from the Benro
     * Connect APK contract: `mode:<m>;adj:<a>;` with subtype 1. Observed values:
     * add fast/slow = -4/-1, drop fast/slow = 4/1, always mode 1.
     */
    suspend fun adjustManualFocus(mode: Int, adj: Int): FocusJogResult {
        if (mode != 1 || adj !in MANUAL_FOCUS_ADJUSTMENTS) return FocusJogResult(
            code = Codes.BenroCamera.SET_FOCUS_ADJ,
            sent = false,
            error = "Unsupported manual-focus adjustment mode=$mode adj=$adj",
        )
        return sendBenroJog(Codes.BenroCamera.SET_FOCUS_ADJ, "mode:$mode;adj:$adj;")
    }

    /**
     * Semantic wrappers for UI controls.
     *
     * Field qualification on the K-3 III (o-v9i, 2026-09-13) established that
     * the 311 `adj` sign is the OPPOSITE of the earlier assumption: positive
     * values move the lens FAR and negative values move it NEAR. The earlier
     * "positive = Near" mapping (derived from the APK's ambiguous
     * "add"/"drop" labels) was confirmed wrong-way-round in the field on the
     * K-3 III, so the semantic wrappers now send:
     *   Near -> negative adj (-1 / -4 fast)
     *   Far  -> positive adj (+1 / +4 fast)
     * Keeping that conversion here prevents UI labels from reinterpreting the
     * APK's ambiguous "add"/"drop" names backwards.
     */
    suspend fun adjustManualFocusNear(fast: Boolean = false): FocusJogResult =
        adjustManualFocus(mode = 1, adj = if (fast) -4 else -1)

    suspend fun adjustManualFocusFar(fast: Boolean = false): FocusJogResult =
        adjustManualFocus(mode = 1, adj = if (fast) 4 else 1)

    private suspend fun sendBenroJog(code: Int, payload: String): FocusJogResult {
        val reply = session.request(
            code = code,
            payload = payload,
            timeoutMs = 10_000,
            subtype = 1,
        ) { it }
        return when (reply) {
            is MountSession.CmdResult.Ok -> {
                val ret = reply.value.int("ret")
                FocusJogResult(
                    code = code,
                    // A jog is only "accepted" when the camera acknowledged it with
                    // an explicit non-negative ret; a same-code frame with no/malformed
                    // ret is not success even though the frame was sent.
                    accepted = ret != null && ret >= 0,
                    raw = reply.value.raw.orEmpty(),
                    ret = ret,
                )
            }
            // Post-write: the frame was dispatched before the timeout/disconnect,
            // so [sent] stays true (a jog may be active even though its ack was
            // lost) while [accepted] is false. See issue #77.
            is MountSession.CmdResult.Timeout -> FocusJogResult(
                code, accepted = false, error = "TIMEOUT", raw = "TIMEOUT",
            )
            is MountSession.CmdResult.ProtocolError -> FocusJogResult(
                code, accepted = false, error = reply.message, raw = "ERROR: ${reply.message}",
            )
        }
    }

    /**
     * Result of a camera liveview (preview) command.
     *
     * Contract (docs/PROTOCOL.md §3.4.2, K-3 III v9d live-verified 2026-09-11):
     *  - SET 291 `state:1;`/`state:0;` replies `state:<n>;ret:<code>;` — success
     *    requires an explicit `ret >= 0`.
     *  - GET 292 (empty payload) replies `state:<0|1>;` with NO `ret` field — a
     *    missing ret is normal here, so [accepted] only applies to SET results.
     * [sent] means this process attempted to hand the frame to the connection;
     * it does not mean the camera acknowledged it. A timeout or disconnect after
     * that point is delivery-unknown and must not be retried as if unsent.
     * The image data itself streams on the separate 8080 multipart endpoint;
     * these commands only control the stream.
     */
    data class PreviewResult(
        val code: Int,
        val sent: Boolean = true,
        val error: String? = null,
        val raw: String? = null,
        val state: Int? = null,
        val ret: Int? = null,
    ) {
        /** True only when the reply carried an explicit non-negative `ret`. */
        val accepted: Boolean get() = sent && raw != null && raw != "TIMEOUT" &&
            !raw.startsWith("ERROR:") && ret != null && ret >= 0
    }

    /**
     * Start or stop the camera liveview (291), APK contract `state:<0|1>;` with
     * subtype 2. Starting opens the 8080 multipart JPEG stream; stopping closes
     * it. Live-verified on K-3 III v9d (issue #80 evidence).
     */
    suspend fun setCameraPreview(on: Boolean): PreviewResult {
        val payload = "state:${if (on) 1 else 0};"
        return sendBenroPreview(Codes.BenroCamera.SET_CAMERA_PREVIEW, payload)
    }

    /**
     * Query the current liveview state (292), empty payload, subtype 2. The reply
     * carries `state:` but no `ret` — [PreviewResult.accepted] is not meaningful
     * for GET results; use [PreviewResult.state] instead.
     */
    suspend fun queryCameraPreview(): PreviewResult {
        return sendBenroPreview(Codes.BenroCamera.GET_CAMERA_PREVIEW, EMPTY_CONTENT)
    }

    private suspend fun sendBenroPreview(code: Int, payload: String): PreviewResult {
        var writeAttempted = false
        val reply = session.request(
            code = code,
            payload = payload,
            timeoutMs = 10_000,
            subtype = 2,
            onWriteAttempted = { writeAttempted = true },
        ) { it }
        return when (reply) {
            is MountSession.CmdResult.Ok -> PreviewResult(
                code = code,
                raw = reply.value.raw.orEmpty(),
                state = reply.value.int("state"),
                ret = reply.value.int("ret"),
            )
            is MountSession.CmdResult.Timeout -> PreviewResult(code, sent = writeAttempted, error = "TIMEOUT", raw = "TIMEOUT")
            is MountSession.CmdResult.ProtocolError -> PreviewResult(
                code, sent = writeAttempted, error = reply.message, raw = "ERROR: ${reply.message}",
            )
        }
    }

    /**
     * Result of a task-3 camera parameter command (image format 282, control mode
     * 296/297, exposure time 298/299, interval type 306/307).
     *
     * Contract (docs/PROTOCOL.md §3.4.3, APK-derived):
     *  - GET queries (282/296/298/306) reply with a value field (`format:` / `mode:` /
     *    `ExTime:` / raw passthrough) and NO `ret` — [value] carries the answer.
     *  - SET commands (297/299) reply `ret:<n>;` only — success requires an explicit
     *    `ret >= 0`.
     *  - Interval-type SET (307) is fire-and-forget with no observed reply; [sent]
     *    reflects that the frame was written, not that the camera acknowledged it.
     */
    data class CameraParamResult(
        val code: Int,
        val sent: Boolean = true,
        val error: String? = null,
        val raw: String? = null,
        val value: String? = null,
        val ret: Int? = null,
        /**
         * Whether this command's success contract requires an explicit `ret >= 0`.
         * SET commands (297/299) reply `ret:<n>;` only, so a missing or malformed
         * `ret` must NOT display as success. GET queries and the fire-and-forget
         * interval-type SET (307) have no `ret` field — their success is
         * value/reply-based — so they set this to false.
         */
        val requiresRet: Boolean = false,
    ) {
        /**
         * True when the frame was written and the command's success contract is met:
         * for `requiresRet` commands an explicit non-negative `ret` must have arrived;
         * otherwise a clean (non-timeout, non-error) reply suffices.
         */
        val accepted: Boolean get() = sent && raw != null && raw != "TIMEOUT" &&
            !raw.startsWith("ERROR:") && (!requiresRet || (ret != null && ret >= 0))
    }

    /** Result of a video record status command (263). */
    data class VideoRecordResult(
        val code: Int,
        /** True when this process attempted to hand the frame to the connection. */
        val sent: Boolean = true,
        val error: String? = null,
        val raw: String? = null,
        val state: String? = null,
        val recordState: String? = null,
        val ret: Int? = null,
        val requestedState: String? = null,
    ) {
        /** True only when the camera echoes the requested normal state (0 or 1). */
        val accepted: Boolean get() = sent && raw != null && raw != "TIMEOUT" &&
            !raw.startsWith("ERROR:") && state == requestedState && state in VIDEO_RECORD_STATES
    }

    /** Result of a photo record status command (264 subtype 2). */
    data class PhotoRecordResult(
        val code: Int,
        /** True when this process attempted to hand the frame to the connection. */
        val sent: Boolean = true,
        val error: String? = null,
        val raw: String? = null,
        val state: String? = null,
        val requestedState: String? = null,
    ) {
        /** True only when the camera echoes the requested state (0 or 1). */
        val accepted: Boolean get() = sent && raw != null && raw != "TIMEOUT" &&
            !raw.startsWith("ERROR:") && state == requestedState && state in PHOTO_RECORD_STATES
    }

    /**
     * Query the camera image format (282). APK contract: subtype **4**, `-100` payload,
     * reply `format:<str>;`. The value is a firmware string (e.g. "RAW"/"JPEG"), not an
     * index — do not parse it as an int.
     */
    suspend fun queryImageFormat(): CameraParamResult =
        sendBenroParamQuery(Codes.BenroCamera.GET_IMG_FORMAT, "format", subtype = 4)

    /** Query the camera control mode (296). Reply `mode:<0|1>;` (0=USB, 1=HDMI take-model). */
    suspend fun queryControlMode(): CameraParamResult =
        sendBenroParamQuery(Codes.BenroCamera.GET_CONTROL_MODE, "mode", subtype = 2)

    /**
     * Set the camera control mode (297), `mode:<m>;` with subtype 2. Only the APK-observed
     * values 0 (USB) and 1 (HDMI) are accepted; anything else fails before writing.
     */
    suspend fun setControlMode(mode: Int): CameraParamResult {
        if (mode !in CONTROL_MODES) return CameraParamResult(
            code = Codes.BenroCamera.SET_CONTROL_MODE,
            sent = false,
            error = "Unsupported control mode=$mode (observed: ${CONTROL_MODES})",
        )
        return sendBenroParamSet(Codes.BenroCamera.SET_CONTROL_MODE, "mode:$mode;")
    }

    /** Query the camera exposure-time index (298). Reply `ExTime:<v>;` — a model-dependent index. */
    suspend fun queryExposureTime(): CameraParamResult =
        sendBenroParamQuery(Codes.BenroCamera.GET_EX_TIME, "ExTime", subtype = 2)

    /**
     * Set the camera exposure time (299), `ExTime:<v>;` with subtype 2. Benro Connect sends
     * the value in **milliseconds** (`minute*60*1000 + second*1000 + millisecond`, see
     * ParameterItemLayout.updateCableReleaseShutterTime); we accept any non-negative int so
     * callers can pass either a model-dependent index or a millisecond duration.
     */
    suspend fun setExposureTime(index: Int): CameraParamResult {
        if (index < 0) return CameraParamResult(
            code = Codes.BenroCamera.SET_EX_TIME,
            sent = false,
            error = "Unsupported exposure-time index=$index (must be >= 0)",
        )
        return sendBenroParamSet(Codes.BenroCamera.SET_EX_TIME, "ExTime:$index;")
    }

    /**
     * Query the timelapse interval type (306). APK quirk: sends a literal **empty** payload
     * (not `-100`) and the stock app broadcasts the whole reply with no field parse, so the
     * answer is returned in [CameraParamResult.raw] / [CameraParamResult.value].
     */
    suspend fun queryIntervalType(): CameraParamResult {
        val reply = session.request(
            code = Codes.BenroCamera.GET_INTERVAL_TYPE,
            payload = "",
            timeoutMs = 10_000,
            subtype = 2,
        ) { it }
        return when (reply) {
            is MountSession.CmdResult.Ok -> CameraParamResult(
                code = Codes.BenroCamera.GET_INTERVAL_TYPE,
                raw = reply.value.raw.orEmpty(),
                value = reply.value.raw?.trim()?.removeSuffix(";"),
            )
            is MountSession.CmdResult.Timeout -> CameraParamResult(
                Codes.BenroCamera.GET_INTERVAL_TYPE, sent = false, error = "TIMEOUT", raw = "TIMEOUT",
            )
            is MountSession.CmdResult.ProtocolError -> CameraParamResult(
                Codes.BenroCamera.GET_INTERVAL_TYPE, sent = false, error = reply.message,
                raw = "ERROR: ${reply.message}",
            )
        }
    }

    /**
     * Set the timelapse interval type (307), `type:<t>` with subtype 2. APK quirk: **no
     * trailing semicolon** and fire-and-forget (no reply parser registered), so this uses a
     * one-way send — [CameraParamResult.sent] means "frame written", not "camera acked".
     */
    suspend fun setIntervalType(type: Int): CameraParamResult {
        if (type !in INTERVAL_TYPES) return CameraParamResult(
            code = Codes.BenroCamera.SET_INTERVAL_TYPE,
            sent = false,
            error = "Unsupported interval type=$type (observed: ${INTERVAL_TYPES})",
        )
        return try {
            session.send(Codes.BenroCamera.SET_INTERVAL_TYPE, "type:$type", subtype = 2)
            CameraParamResult(code = Codes.BenroCamera.SET_INTERVAL_TYPE, raw = "sent (fire-and-forget)")
        } catch (e: Exception) {
            CameraParamResult(
                code = Codes.BenroCamera.SET_INTERVAL_TYPE,
                sent = false, error = e.message, raw = "ERROR: ${e.message}",
            )
        }
    }

    /**
     * Start or stop video recording (263), `state:<0|1>;` with subtype 2. The
     * APK response is a state echo; `state:-1` is a non-success terminal reply.
     */
    suspend fun setVideoRecordStatus(recording: Boolean): VideoRecordResult {
        val requestedState = if (recording) "1" else "0"
        var writeAttempted = false
        val reply = session.request(
            code = Codes.BenroCamera.SET_VIDEO_RECORD_STATUS,
            payload = "state:$requestedState;",
            timeoutMs = 10_000,
            subtype = 2,
            onWriteAttempted = { writeAttempted = true },
        ) { it }
        return when (reply) {
            is MountSession.CmdResult.Ok -> {
                val state = reply.value["state"]?.trim()
                val (recordState, ret) = when (state) {
                    "0" -> "recordComplete" to 0
                    "1" -> "recordStart" to 0
                    "-1" -> "recordStart" to -1
                    else -> null to null
                }
                VideoRecordResult(
                    code = Codes.BenroCamera.SET_VIDEO_RECORD_STATUS,
                    raw = reply.value.raw.orEmpty(),
                    state = state,
                    recordState = recordState,
                    ret = ret,
                    requestedState = requestedState,
                )
            }
            is MountSession.CmdResult.Timeout -> VideoRecordResult(
                Codes.BenroCamera.SET_VIDEO_RECORD_STATUS, sent = writeAttempted,
                error = "TIMEOUT", raw = "TIMEOUT", requestedState = requestedState,
            )
            is MountSession.CmdResult.ProtocolError -> VideoRecordResult(
                Codes.BenroCamera.SET_VIDEO_RECORD_STATUS, sent = writeAttempted,
                error = reply.message, raw = "ERROR: ${reply.message}", requestedState = requestedState,
            )
        }
    }

    /**
     * Result of one delayed-shot step (272). The stock parser
     * (`parseSP_DELAY_SHOT`) extracts `step:`, `ret:`, `state:` and
     * `photoNum:`; success requires an explicit non-negative `ret`.
     * [sent] is false only for pre-send validation failures.
     */
    data class DelayedShotResult(
        val code: Int,
        val step: Int,
        val sent: Boolean = true,
        val accepted: Boolean = false,
        val error: String? = null,
        val raw: String? = null,
        val ret: Int? = null,
        val state: String? = null,
        val photoNum: Int? = null,
    )

    /**
     * Delayed-shot workflow (272, subtype 2), derived from the Benro Connect
     * APK (`PolarisOrderCommunication.SP_DELAY_SHOT_*`, issue #82):
     * step 1 start/preview, step 2 point submission (opaque payload built by
     * the caller), step 3 end (`point/time/photoCnt/preview`), step 4 query
     * shooting count, step 5 shooting complete, step 6 process complete,
     * step 7 cancel, step 8 end-back-setting set, step 9 end-back-setting get.
     * Qualification-only: no UI exposes this until hardware passes (#63).
     */
    suspend fun delayedShotStart(): DelayedShotResult =
        sendDelayedShotStep(1, "step:1;")

    suspend fun delayedShotSendPoint(payload: String): DelayedShotResult {
        if (payload.isBlank()) return DelayedShotResult(
            code = Codes.BenroCamera.DELAY_SHOT, step = 2, sent = false,
            error = "Delayed-shot point payload must not be blank",
        )
        return sendDelayedShotStep(2, payload)
    }

    suspend fun delayedShotSendEnd(
        point: Int,
        time: Int,
        photoCnt: Int,
        preview: Boolean,
    ): DelayedShotResult {
        if (point < 0 || time < 0 || photoCnt < 0) return DelayedShotResult(
            code = Codes.BenroCamera.DELAY_SHOT, step = 3, sent = false,
            error = "Unsupported delayed-shot end point=$point time=$time photoCnt=$photoCnt",
        )
        // Stock format preserves the doubled separator before preview:.
        val payload = "step:3;point:$point;time:$time;photoCnt:$photoCnt;;preview:${if (preview) 1 else 0};"
        return sendDelayedShotStep(3, payload)
    }

    suspend fun delayedShotQueryShootingNum(): DelayedShotResult =
        sendDelayedShotStep(4, "step:4;")

    suspend fun delayedShotShootingComplete(): DelayedShotResult =
        sendDelayedShotStep(5, "step:5;")

    suspend fun delayedShotProcessComplete(): DelayedShotResult =
        sendDelayedShotStep(6, "step:6;")

    suspend fun delayedShotCancel(): DelayedShotResult =
        sendDelayedShotStep(7, "step:7;")

    suspend fun delayedShotSetEndBackSetting(state: Int): DelayedShotResult {
        if (state !in 0..1) return DelayedShotResult(
            code = Codes.BenroCamera.DELAY_SHOT, step = 8, sent = false,
            error = "Unsupported delayed-shot end-back state=$state",
        )
        return sendDelayedShotStep(8, "step:8;state:$state;")
    }

    suspend fun delayedShotGetEndBackSetting(): DelayedShotResult =
        sendDelayedShotStep(9, "step:9;")

    private suspend fun sendDelayedShotStep(step: Int, payload: String): DelayedShotResult {
        var writeAttempted = false
        val reply = session.request(
            code = Codes.BenroCamera.DELAY_SHOT,
            payload = payload,
            timeoutMs = 10_000,
            subtype = 2,
            onWriteAttempted = { writeAttempted = true },
        ) { it }
        return when (reply) {
            is MountSession.CmdResult.Ok -> {
                val ret = reply.value.int("ret")
                DelayedShotResult(
                    code = Codes.BenroCamera.DELAY_SHOT,
                    step = step,
                    sent = writeAttempted,
                    accepted = ret != null && ret >= 0,
                    raw = reply.value.raw.orEmpty(),
                    ret = ret,
                    state = reply.value["state"]?.trim(),
                    photoNum = reply.value.int("photoNum"),
                )
            }
            is MountSession.CmdResult.Timeout -> DelayedShotResult(
                Codes.BenroCamera.DELAY_SHOT, step, sent = writeAttempted,
                error = "TIMEOUT", raw = "TIMEOUT",
            )
            is MountSession.CmdResult.ProtocolError -> DelayedShotResult(
                Codes.BenroCamera.DELAY_SHOT, step, sent = writeAttempted,
                error = reply.message, raw = "ERROR: ${reply.message}",
            )
        }
    }

    /**
     * Result of one focus-stack step (270). The stock parser
     * (`parseSP_FOCUS_STACK`) extracts `step:`, `ret:` and `state:`;
     * success requires an explicit non-negative `ret`.
     */
    data class FocusStackResult(
        val code: Int,
        val step: Int,
        val sent: Boolean = true,
        val accepted: Boolean = false,
        val error: String? = null,
        val raw: String? = null,
        val ret: Int? = null,
        val state: String? = null,
    )

    /**
     * Focus-stack workflow (270, subtype 2), derived from the Benro Connect
     * APK (`PolarisOrderCommunication.SP_FOCUS_STACK_*`, issue #83):
     * step 1 MF-set start, step 2 MF-set end, step 3 start
     * (`<params>isp:<0|1>;`), step 4 stop, step 5 completion, step 6 cancel,
     * step 7 running-info query, step 8 preview start (`<params>`),
     * step 9 preview end, step 10 preview cancel. The parameter string is
     * built by the shooting-model layout in the stock app and passed through
     * opaquely here. Qualification-only: no UI until hardware passes (#63).
     */
    suspend fun focusStackMfSetStart(): FocusStackResult =
        sendFocusStackStep(1, "step:1;")

    suspend fun focusStackMfSetEnd(): FocusStackResult =
        sendFocusStackStep(2, "step:2;")

    suspend fun focusStackStart(parameters: String, isp: Boolean): FocusStackResult {
        if (parameters.isBlank()) return FocusStackResult(
            code = Codes.BenroCamera.FOCUS_STACK, step = 3, sent = false,
            error = "Focus-stack start parameters must not be blank",
        )
        return sendFocusStackStep(3, "step:3;" + parameters + "isp:${if (isp) 1 else 0};")
    }

    suspend fun focusStackStop(): FocusStackResult =
        sendFocusStackStep(4, "step:4;")

    suspend fun focusStackCompletion(): FocusStackResult =
        sendFocusStackStep(5, "step:5;")

    suspend fun focusStackCancel(): FocusStackResult =
        sendFocusStackStep(6, "step:6;")

    suspend fun focusStackRunningInfo(): FocusStackResult =
        sendFocusStackStep(7, "step:7;")

    suspend fun focusStackStartPreview(parameters: String): FocusStackResult {
        if (parameters.isBlank()) return FocusStackResult(
            code = Codes.BenroCamera.FOCUS_STACK, step = 8, sent = false,
            error = "Focus-stack preview parameters must not be blank",
        )
        return sendFocusStackStep(8, "step:8;" + parameters)
    }

    suspend fun focusStackPreviewEnd(): FocusStackResult =
        sendFocusStackStep(9, "step:9;")

    suspend fun focusStackPreviewCancel(): FocusStackResult =
        sendFocusStackStep(10, "step:10;")

    private suspend fun sendFocusStackStep(step: Int, payload: String): FocusStackResult {
        var writeAttempted = false
        val reply = session.request(
            code = Codes.BenroCamera.FOCUS_STACK,
            payload = payload,
            timeoutMs = 10_000,
            subtype = 2,
            onWriteAttempted = { writeAttempted = true },
        ) { it }
        return when (reply) {
            is MountSession.CmdResult.Ok -> {
                val ret = reply.value.int("ret")
                FocusStackResult(
                    code = Codes.BenroCamera.FOCUS_STACK,
                    step = step,
                    sent = writeAttempted,
                    accepted = ret != null && ret >= 0,
                    raw = reply.value.raw.orEmpty(),
                    ret = ret,
                    state = reply.value["state"]?.trim(),
                )
            }
            is MountSession.CmdResult.Timeout -> FocusStackResult(
                Codes.BenroCamera.FOCUS_STACK, step, sent = writeAttempted,
                error = "TIMEOUT", raw = "TIMEOUT",
            )
            is MountSession.CmdResult.ProtocolError -> FocusStackResult(
                Codes.BenroCamera.FOCUS_STACK, step, sent = writeAttempted,
                error = reply.message, raw = "ERROR: ${reply.message}",
            )
        }
    }

    /**
     * Result of one HDR step (280). The stock parser (`parseSP_HDR`)
     * extracts `step:`, `ret:` and `state:`; success requires an explicit
     * non-negative `ret`.
     */
    data class HdrResult(
        val code: Int,
        val step: Int,
        val sent: Boolean = true,
        val accepted: Boolean = false,
        val error: String? = null,
        val raw: String? = null,
        val ret: Int? = null,
        val state: String? = null,
    )

    /**
     * HDR workflow (280, subtype 2), derived from the Benro Connect APK
     * (`PolarisOrderCommunication.SP_HDR_*`, issue #84): step 1 start
     * (`isp:<0|1>;<params>` — note isp precedes the opaque parameter string,
     * unlike focus-stack), step 2 end, step 3 complete, step 4 cancel.
     * Qualification-only: no UI until hardware passes (#63).
     */
    suspend fun hdrStart(parameters: String, isp: Boolean): HdrResult {
        if (parameters.isBlank()) return HdrResult(
            code = Codes.BenroCamera.HDR, step = 1, sent = false,
            error = "HDR start parameters must not be blank",
        )
        return sendHdrStep(1, "step:1;isp:${if (isp) 1 else 0};" + parameters)
    }

    suspend fun hdrEnd(): HdrResult = sendHdrStep(2, "step:2;")

    suspend fun hdrComplete(): HdrResult = sendHdrStep(3, "step:3;")

    suspend fun hdrCancel(): HdrResult = sendHdrStep(4, "step:4;")

    private suspend fun sendHdrStep(step: Int, payload: String): HdrResult {
        var writeAttempted = false
        val reply = session.request(
            code = Codes.BenroCamera.HDR,
            payload = payload,
            timeoutMs = 10_000,
            subtype = 2,
            onWriteAttempted = { writeAttempted = true },
        ) { it }
        return when (reply) {
            is MountSession.CmdResult.Ok -> {
                val ret = reply.value.int("ret")
                HdrResult(
                    code = Codes.BenroCamera.HDR,
                    step = step,
                    sent = writeAttempted,
                    accepted = ret != null && ret >= 0,
                    raw = reply.value.raw.orEmpty(),
                    ret = ret,
                    state = reply.value["state"]?.trim(),
                )
            }
            is MountSession.CmdResult.Timeout -> HdrResult(
                Codes.BenroCamera.HDR, step, sent = writeAttempted,
                error = "TIMEOUT", raw = "TIMEOUT",
            )
            is MountSession.CmdResult.ProtocolError -> HdrResult(
                Codes.BenroCamera.HDR, step, sent = writeAttempted,
                error = reply.message, raw = "ERROR: ${reply.message}",
            )
        }
    }

    /**
     * Result of one panorama step (271). The stock parser
     * (`parseSP_PANORAMIC`) extracts `step:`, `ret:`, `num:`, `state:` and
     * `pause:`; success requires an explicit non-negative `ret`.
     */
    data class PanoramaResult(
        val code: Int,
        val step: Int,
        val sent: Boolean = true,
        val accepted: Boolean = false,
        val error: String? = null,
        val raw: String? = null,
        val ret: Int? = null,
        val state: String? = null,
        val num: Int? = null,
        val pause: String? = null,
    )

    /**
     * Panorama workflow (271, subtype 2), derived from the Benro Connect APK
     * (`PolarisOrderCommunication.SP_PANORAMIC_*`, issue #85). This resolves
     * the documented 271 conflict: the APK proves 271 is panorama, so the
     * legacy inferred `CAM_SET_IMG_SIZE` name is deprecated (kept only for
     * simulator/test compatibility) and must not be used for new work.
     *
     * START payload: `<params>isp:<0|1>;bgsem:<15|0>;num:<n>;bulb:<sec>;`
     * plus optional `dir:<0|1>;` in the 7-arg overload. Steps: 3 completion
     * number, 4 end, 5 completion, 6 cancel. Qualification-only: no UI
     * until hardware passes (#63).
     */
    suspend fun panoramaStart(
        parameters: String,
        num: Int,
        isp: Boolean,
        peopleRemove: Boolean,
        bulbSeconds: Int,
        direction: Boolean? = null,
    ): PanoramaResult {
        if (parameters.isBlank() || num < 0 || bulbSeconds < 0) return PanoramaResult(
            code = Codes.BenroCamera.PANORAMIC, step = 1, sent = false,
            error = "Unsupported panorama start num=$num bulb=$bulbSeconds blank=${parameters.isBlank()}",
        )
        val payload = buildString {
            append(parameters)
            append("isp:${if (isp) 1 else 0};")
            append("bgsem:${if (peopleRemove) 15 else 0};")
            append("num:$num;bulb:$bulbSeconds;")
            if (direction != null) append("dir:${if (direction) 1 else 0};")
        }
        return sendPanoramaStep(1, payload)
    }

    suspend fun panoramaCompletionNumber(): PanoramaResult =
        sendPanoramaStep(3, "step:3;")

    suspend fun panoramaEnd(): PanoramaResult =
        sendPanoramaStep(4, "step:4;")

    suspend fun panoramaCompletion(): PanoramaResult =
        sendPanoramaStep(5, "step:5;")

    suspend fun panoramaCancel(): PanoramaResult =
        sendPanoramaStep(6, "step:6;")

    private suspend fun sendPanoramaStep(step: Int, payload: String): PanoramaResult {
        var writeAttempted = false
        val reply = session.request(
            code = Codes.BenroCamera.PANORAMIC,
            payload = payload,
            timeoutMs = 10_000,
            subtype = 2,
            onWriteAttempted = { writeAttempted = true },
        ) { it }
        return when (reply) {
            is MountSession.CmdResult.Ok -> {
                val ret = reply.value.int("ret")
                PanoramaResult(
                    code = Codes.BenroCamera.PANORAMIC,
                    step = step,
                    sent = writeAttempted,
                    accepted = ret != null && ret >= 0,
                    raw = reply.value.raw.orEmpty(),
                    ret = ret,
                    state = reply.value["state"]?.trim(),
                    num = reply.value.int("num"),
                    pause = reply.value["pause"]?.trim(),
                )
            }
            is MountSession.CmdResult.Timeout -> PanoramaResult(
                Codes.BenroCamera.PANORAMIC, step, sent = writeAttempted,
                error = "TIMEOUT", raw = "TIMEOUT",
            )
            is MountSession.CmdResult.ProtocolError -> PanoramaResult(
                Codes.BenroCamera.PANORAMIC, step, sent = writeAttempted,
                error = reply.message, raw = "ERROR: ${reply.message}",
            )
        }
    }

    /**
     * Result of one sun-shot step (277). The stock parser
     * (`parseSP_SUN_SHOT`) extracts `step:` and `ret:`; success requires an
     * explicit non-negative `ret`.
     */
    data class SunShotResult(
        val code: Int,
        val step: Int,
        val sent: Boolean = true,
        val accepted: Boolean = false,
        val error: String? = null,
        val raw: String? = null,
        val ret: Int? = null,
    )

    /**
     * Sun-shot workflow (277, subtype 2), derived from the Benro Connect APK
     * (`PolarisOrderCommunication.SP_SUN_SHOT_*`, issue #86): START passes the
     * shooting-model parameter string through opaquely (no step prefix);
     * step 2 cancel, step 3 end, step 4 complete, step 5 appointment-end.
     * Qualification-only: no UI until hardware passes (#63).
     */
    suspend fun sunShotStart(parameters: String): SunShotResult {
        if (parameters.isBlank()) return SunShotResult(
            code = Codes.BenroCamera.SUN_SHOT, step = 1, sent = false,
            error = "Sun-shot start parameters must not be blank",
        )
        return sendSunShotStep(1, parameters)
    }

    suspend fun sunShotCancel(): SunShotResult = sendSunShotStep(2, "step:2;")

    suspend fun sunShotEnd(): SunShotResult = sendSunShotStep(3, "step:3;")

    suspend fun sunShotComplete(): SunShotResult = sendSunShotStep(4, "step:4;")

    suspend fun sunShotAppointmentEnd(): SunShotResult = sendSunShotStep(5, "step:5;")

    private suspend fun sendSunShotStep(step: Int, payload: String): SunShotResult {
        var writeAttempted = false
        val reply = session.request(
            code = Codes.BenroCamera.SUN_SHOT,
            payload = payload,
            timeoutMs = 10_000,
            subtype = 2,
            onWriteAttempted = { writeAttempted = true },
        ) { it }
        return when (reply) {
            is MountSession.CmdResult.Ok -> {
                val ret = reply.value.int("ret")
                SunShotResult(
                    code = Codes.BenroCamera.SUN_SHOT,
                    step = step,
                    sent = writeAttempted,
                    accepted = ret != null && ret >= 0,
                    raw = reply.value.raw.orEmpty(),
                    ret = ret,
                )
            }
            is MountSession.CmdResult.Timeout -> SunShotResult(
                Codes.BenroCamera.SUN_SHOT, step, sent = writeAttempted,
                error = "TIMEOUT", raw = "TIMEOUT",
            )
            is MountSession.CmdResult.ProtocolError -> SunShotResult(
                Codes.BenroCamera.SUN_SHOT, step, sent = writeAttempted,
                error = reply.message, raw = "ERROR: ${reply.message}",
            )
        }
    }

    /**
     * Result of one PLC/precompile step (283). The stock parser
     * (`parseSP_PLC`) extracts `step:` and `ret:`.
     */
    data class PlcResult(
        val code: Int,
        val step: Int,
        val sent: Boolean = true,
        val accepted: Boolean = false,
        val error: String? = null,
        val raw: String? = null,
        val ret: Int? = null,
    )

    /**
     * PLC / precompile-shot workflow (283, subtype 2), derived from the Benro
     * Connect APK (`PolarisOrderCommunication.SP_PRECOMPILE_SHOT_*` +
     * `parseSP_PLC`, issue #86): step 1 start, step 2 parameter submission
     * (opaque payload), step 3 end-point (`step:3;<params>`), step 4
     * appointment time (`step:4;time:<t>;`), step 5 runtime query, step 6
     * cancel. Qualification-only: no UI until hardware passes (#63).
     */
    suspend fun plcStart(): PlcResult = sendPlcStep(1, "step:1;")

    suspend fun plcSendParameter(payload: String): PlcResult {
        if (payload.isBlank()) return PlcResult(
            code = Codes.BenroCamera.PLC, step = 2, sent = false,
            error = "PLC parameter payload must not be blank",
        )
        return sendPlcStep(2, payload)
    }

    suspend fun plcEndPoint(parameters: String): PlcResult {
        if (parameters.isBlank()) return PlcResult(
            code = Codes.BenroCamera.PLC, step = 3, sent = false,
            error = "PLC end-point parameters must not be blank",
        )
        return sendPlcStep(3, "step:3;" + parameters)
    }

    suspend fun plcSetAppointmentTime(time: String): PlcResult {
        if (time.isBlank()) return PlcResult(
            code = Codes.BenroCamera.PLC, step = 4, sent = false,
            error = "PLC appointment time must not be blank",
        )
        return sendPlcStep(4, "step:4;time:$time;")
    }

    suspend fun plcRuntime(): PlcResult = sendPlcStep(5, "step:5;")

    suspend fun plcCancel(): PlcResult = sendPlcStep(6, "step:6;")

    private suspend fun sendPlcStep(step: Int, payload: String): PlcResult {
        var writeAttempted = false
        val reply = session.request(
            code = Codes.BenroCamera.PLC,
            payload = payload,
            timeoutMs = 10_000,
            subtype = 2,
            onWriteAttempted = { writeAttempted = true },
        ) { it }
        return when (reply) {
            is MountSession.CmdResult.Ok -> {
                val ret = reply.value.int("ret")
                PlcResult(
                    code = Codes.BenroCamera.PLC,
                    step = step,
                    sent = writeAttempted,
                    accepted = ret != null && ret >= 0,
                    raw = reply.value.raw.orEmpty(),
                    ret = ret,
                )
            }
            is MountSession.CmdResult.Timeout -> PlcResult(
                Codes.BenroCamera.PLC, step, sent = writeAttempted,
                error = "TIMEOUT", raw = "TIMEOUT",
            )
            is MountSession.CmdResult.ProtocolError -> PlcResult(
                Codes.BenroCamera.PLC, step, sent = writeAttempted,
                error = reply.message, raw = "ERROR: ${reply.message}",
            )
        }
    }

    /**
     * Result of one people-removal step (289). The stock parser
     * (`parseSP_REMOVE_PEOPLE_SHOT`) extracts `step:` and `ret:`.
     */
    data class PeopleRemovalResult(
        val code: Int,
        val step: Int,
        val sent: Boolean = true,
        val accepted: Boolean = false,
        val error: String? = null,
        val raw: String? = null,
        val ret: Int? = null,
    )

    /**
     * People-removal workflow (289, subtype 2), derived from the Benro
     * Connect APK (`PolarisOrderCommunication.SP_REMOVE_PEOPLE_SHOT_*`,
     * issue #86): step 1 start (`bulb:<sec>;num:<n>;`), step 2 count query,
     * step 3 end, step 4 complete, step 5 cancel. Qualification-only.
     */
    suspend fun peopleRemovalStart(bulbSeconds: Int, num: Int): PeopleRemovalResult {
        if (bulbSeconds < 0 || num < 0) return PeopleRemovalResult(
            code = Codes.BenroCamera.REMOVE_PEOPLE_SHOT, step = 1, sent = false,
            error = "Unsupported people-removal start bulb=$bulbSeconds num=$num",
        )
        return sendPeopleRemovalStep(1, "step:1;bulb:$bulbSeconds;num:$num;")
    }

    suspend fun peopleRemovalNum(): PeopleRemovalResult =
        sendPeopleRemovalStep(2, "step:2;")

    suspend fun peopleRemovalEnd(): PeopleRemovalResult =
        sendPeopleRemovalStep(3, "step:3;")

    suspend fun peopleRemovalComplete(): PeopleRemovalResult =
        sendPeopleRemovalStep(4, "step:4;")

    suspend fun peopleRemovalCancel(): PeopleRemovalResult =
        sendPeopleRemovalStep(5, "step:5;")

    private suspend fun sendPeopleRemovalStep(step: Int, payload: String): PeopleRemovalResult {
        var writeAttempted = false
        val reply = session.request(
            code = Codes.BenroCamera.REMOVE_PEOPLE_SHOT,
            payload = payload,
            timeoutMs = 10_000,
            subtype = 2,
            onWriteAttempted = { writeAttempted = true },
        ) { it }
        return when (reply) {
            is MountSession.CmdResult.Ok -> {
                val ret = reply.value.int("ret")
                PeopleRemovalResult(
                    code = Codes.BenroCamera.REMOVE_PEOPLE_SHOT,
                    step = step,
                    sent = writeAttempted,
                    accepted = ret != null && ret >= 0,
                    raw = reply.value.raw.orEmpty(),
                    ret = ret,
                )
            }
            is MountSession.CmdResult.Timeout -> PeopleRemovalResult(
                Codes.BenroCamera.REMOVE_PEOPLE_SHOT, step, sent = writeAttempted,
                error = "TIMEOUT", raw = "TIMEOUT",
            )
            is MountSession.CmdResult.ProtocolError -> PeopleRemovalResult(
                Codes.BenroCamera.REMOVE_PEOPLE_SHOT, step, sent = writeAttempted,
                error = reply.message, raw = "ERROR: ${reply.message}",
            )
        }
    }

    /**
     * Result of one holy-grail step (305). The stock parser
     * (`parseSP_HOLY_GRAIL`) extracts `step:`, `ret:` and `state:`.
     */
    data class HolyGrailResult(
        val code: Int,
        val step: Int,
        val sent: Boolean = true,
        val accepted: Boolean = false,
        val error: String? = null,
        val raw: String? = null,
        val ret: Int? = null,
        val state: String? = null,
    )

    /**
     * Holy-grail (day-to-night ramp) settings (305, subtype 2), derived from
     * the Benro Connect APK (`PolarisOrderCommunication.SP_HOLY_GRAIL_*`,
     * issue #86): step 1/2 grail-model set/get, step 3/4 priority set/get
     * (`priority:<a>,<b>,<c>;`), step 5/6 ISO set/get, step 7/8 aperture
     * set/get, step 9/10 shutter set/get, step 11 brightness-curve set
     * (`startTime:<HH,MM>;nodeCnt:<n>;para:<offset,brightness,...>;`),
     * step 12 brightness get. Qualification-only: no UI until hardware
     * passes (#63).
     */
    suspend fun holyGrailSetModel(enabled: Boolean): HolyGrailResult =
        sendHolyGrailStep(1, "step:1;state:${if (enabled) 1 else 0};")

    suspend fun holyGrailGetModel(): HolyGrailResult =
        sendHolyGrailStep(2, "step:2;")

    suspend fun holyGrailSetPriority(a: Int, b: Int, c: Int): HolyGrailResult {
        if (a < 0 || b < 0 || c < 0) return HolyGrailResult(
            code = Codes.BenroCamera.HOLY_GRAIL, step = 3, sent = false,
            error = "Unsupported holy-grail priority $a,$b,$c",
        )
        return sendHolyGrailStep(3, "step:3;priority:$a,$b,$c;")
    }

    suspend fun holyGrailGetPriority(): HolyGrailResult =
        sendHolyGrailStep(4, "step:4;")

    suspend fun holyGrailSetIso(enabled: Boolean, from: Int, to: Int): HolyGrailResult {
        if (from < 0 || to < 0) return HolyGrailResult(
            code = Codes.BenroCamera.HOLY_GRAIL, step = 5, sent = false,
            error = "Unsupported holy-grail ISO $from,$to",
        )
        return sendHolyGrailStep(5, "step:5;state:${if (enabled) 1 else 0};iso:$from,$to;")
    }

    suspend fun holyGrailGetIso(): HolyGrailResult =
        sendHolyGrailStep(6, "step:6;")

    suspend fun holyGrailSetF(enabled: Boolean, from: Float, to: Float): HolyGrailResult {
        if (from < 0f || to < 0f) return HolyGrailResult(
            code = Codes.BenroCamera.HOLY_GRAIL, step = 7, sent = false,
            error = "Unsupported holy-grail f $from,$to",
        )
        return sendHolyGrailStep(7, "step:7;state:${if (enabled) 1 else 0};f:${formatHolyGrailFloat(from)},${formatHolyGrailFloat(to)};")
    }

    suspend fun holyGrailGetF(): HolyGrailResult =
        sendHolyGrailStep(8, "step:8;")

    suspend fun holyGrailSetShutter(enabled: Boolean, values: List<String>): HolyGrailResult {
        if (values.isEmpty() || values.any { it.isBlank() }) return HolyGrailResult(
            code = Codes.BenroCamera.HOLY_GRAIL, step = 9, sent = false,
            error = "Holy-grail shutter values must not be empty/blank",
        )
        return sendHolyGrailStep(9, "step:9;state:${if (enabled) 1 else 0};s:${values.joinToString(",")};")
    }

    suspend fun holyGrailGetShutter(): HolyGrailResult =
        sendHolyGrailStep(10, "step:10;")

    /**
     * Brightness-curve set (step 11). [startTime] is `HH,MM` as built by the
     * stock app; [nodes] are `(minuteOffset, brightness)` pairs rendered as
     * `offset,brightness` comma-joined, mirroring the APK builder.
     */
    suspend fun holyGrailSetBrightness(
        startTime: String,
        nodes: List<Pair<Int, Float>>,
    ): HolyGrailResult {
        if (startTime.isBlank() || nodes.isEmpty()) return HolyGrailResult(
            code = Codes.BenroCamera.HOLY_GRAIL, step = 11, sent = false,
            error = "Holy-grail brightness needs startTime and at least one node",
        )
        val para = nodes.joinToString(",") { (offset, brightness) ->
            "$offset,${formatHolyGrailFloat(brightness)}"
        }
        return sendHolyGrailStep(11, "step:11;startTime:$startTime;nodeCnt:${nodes.size};para:$para;")
    }

    suspend fun holyGrailGetBrightness(): HolyGrailResult =
        sendHolyGrailStep(12, "step:12;")

    private suspend fun sendHolyGrailStep(step: Int, payload: String): HolyGrailResult {
        var writeAttempted = false
        val reply = session.request(
            code = Codes.BenroCamera.HOLY_GRAIL,
            payload = payload,
            timeoutMs = 10_000,
            subtype = 2,
            onWriteAttempted = { writeAttempted = true },
        ) { it }
        return when (reply) {
            is MountSession.CmdResult.Ok -> {
                val ret = reply.value.int("ret")
                HolyGrailResult(
                    code = Codes.BenroCamera.HOLY_GRAIL,
                    step = step,
                    sent = writeAttempted,
                    accepted = ret != null && ret >= 0,
                    raw = reply.value.raw.orEmpty(),
                    ret = ret,
                    state = reply.value["state"]?.trim(),
                )
            }
            is MountSession.CmdResult.Timeout -> HolyGrailResult(
                Codes.BenroCamera.HOLY_GRAIL, step, sent = writeAttempted,
                error = "TIMEOUT", raw = "TIMEOUT",
            )
            is MountSession.CmdResult.ProtocolError -> HolyGrailResult(
                Codes.BenroCamera.HOLY_GRAIL, step, sent = writeAttempted,
                error = reply.message, raw = "ERROR: ${reply.message}",
            )
        }
    }

    /** Stock app formats holy-grail floats with one decimal (`%.1f`). */
    private fun formatHolyGrailFloat(v: Float): String {
        val scaled = kotlin.math.round(v * 10f).toInt()
        val sign = if (scaled < 0) "-" else ""
        val abs = kotlin.math.abs(scaled)
        return "$sign${abs / 10}.${abs % 10}"
    }

    /**
     * Start or stop still-photo recording (264 subtype 2). This deliberately
     * remains separate from [capture], whose 264 subtype-4 contract is a single
     * still shutter release. Bulb seconds must be non-negative; `c` accepts the
     * observed sentinel -1 and non-negative continuation counts.
     */
    suspend fun setPhotoRecordStatus(
        recording: Boolean,
        bulbSeconds: Int = 0,
        continuationCount: Int = -1,
    ): PhotoRecordResult {
        val requestedState = if (recording) "1" else "0"
        if (bulbSeconds < 0 || continuationCount < -1) return PhotoRecordResult(
            code = Codes.BenroCamera.SET_PHOTO_RECORD_STATUS,
            sent = false,
            error = "Unsupported photo status bulb=$bulbSeconds c=$continuationCount",
            requestedState = requestedState,
        )
        var writeAttempted = false
        val reply = session.request(
            code = Codes.BenroCamera.SET_PHOTO_RECORD_STATUS,
            payload = "state:$requestedState;bulb:$bulbSeconds;c:$continuationCount;",
            timeoutMs = 10_000,
            subtype = 2,
            onWriteAttempted = { writeAttempted = true },
        ) { it }
        return when (reply) {
            is MountSession.CmdResult.Ok -> PhotoRecordResult(
                code = Codes.BenroCamera.SET_PHOTO_RECORD_STATUS,
                raw = reply.value.raw.orEmpty(),
                state = reply.value["state"]?.trim(),
                requestedState = requestedState,
            )
            is MountSession.CmdResult.Timeout -> PhotoRecordResult(
                Codes.BenroCamera.SET_PHOTO_RECORD_STATUS, sent = writeAttempted,
                error = "TIMEOUT", raw = "TIMEOUT", requestedState = requestedState,
            )
            is MountSession.CmdResult.ProtocolError -> PhotoRecordResult(
                Codes.BenroCamera.SET_PHOTO_RECORD_STATUS, sent = writeAttempted,
                error = reply.message, raw = "ERROR: ${reply.message}", requestedState = requestedState,
            )
        }
    }

    /**
     * Trigger a bulb exposure with the requested duration (issue #120).
     *
     * Benro Connect's **bulb** path sends only the 264 photo-record
     * (`state:1;bulb:<sec>;c:-1;`, where `<sec>` is total seconds from its
     * minute+second pickers) — it does NOT set EX_TIME in that path. `SP_SET_EX_TIME`
     * (cmd 299, value in **milliseconds**) is issued only by the separate
     * cable-release shutter-time control (`ParameterItemLayout.updateCableReleaseShutterTime`).
     *
     * The #120 symptom ("countdown, then a ~1 s shot") is therefore a firmware
     * misinterpretation of the 264 `bulb:` field as a pre-shot delay rather than the
     * exposure duration. The Polaris firmware patch removes that redundant app-side
     * delay, so the camera's Bulb timer remains the owner of shutter-open duration.
     * This method deliberately does not write EX_TIME as a second, competing timer;
     * it mirrors Benro Connect's wire contract and avoids racing or overwriting the
     * selected Bulb duration.
     */
    suspend fun captureBulb(
        bulbSeconds: Int,
        continuationCount: Int = -1,
    ): PhotoRecordResult {
        if (bulbSeconds <= 0 || continuationCount < -1) return PhotoRecordResult(
            code = Codes.BenroCamera.SET_PHOTO_RECORD_STATUS,
            sent = false,
            error = "Unsupported bulb capture bulb=$bulbSeconds c=$continuationCount",
            requestedState = "1",
        )

        // Benro Connect's Bulb path assumes the camera is already in B and sends
        // only 264/state:1.  Do not send the separate 299 exposure-time write here:
        // it is a different control path, and on some firmware it can race the
        // shutter transition or overwrite the camera's Bulb timer.
        val shutter = queryBenroInfo(Codes.BenroCamera.GET_SHUTTER_INFO, "shutter")
        val shutterLabel = shutter.index?.let { shutter.options.getOrNull(it) }
        if (CameraReleaseMode.fromOption(shutterLabel) != CameraReleaseMode.BULB) return PhotoRecordResult(
            code = Codes.BenroCamera.SET_PHOTO_RECORD_STATUS,
            sent = false,
            error = "Camera is not in Bulb shutter mode (reported ${shutter.raw.ifBlank { "unknown" }})",
            raw = shutter.raw,
            requestedState = "1",
        )
        return setPhotoRecordStatus(
            recording = true,
            bulbSeconds = bulbSeconds,
            continuationCount = continuationCount,
        )
    }

    /** Stop an active Benro Bulb exposure using the matching 264 state-0 edge. */
    suspend fun stopBulb(): PhotoRecordResult = setPhotoRecordStatus(
        recording = false,
        bulbSeconds = 0,
        continuationCount = -1,
    )

    private suspend fun sendBenroParamQuery(code: Int, key: String, subtype: Int): CameraParamResult {
        val reply = session.request(
            code = code,
            payload = EMPTY_CONTENT,
            timeoutMs = 10_000,
            subtype = subtype,
        ) { it }
        return when (reply) {
            is MountSession.CmdResult.Ok -> CameraParamResult(
                code = code,
                raw = reply.value.raw.orEmpty(),
                value = reply.value.fields[key]?.trim(),
            )
            is MountSession.CmdResult.Timeout -> CameraParamResult(code, sent = false, error = "TIMEOUT", raw = "TIMEOUT")
            is MountSession.CmdResult.ProtocolError -> CameraParamResult(
                code, sent = false, error = reply.message, raw = "ERROR: ${reply.message}",
            )
        }
    }

    private suspend fun sendBenroParamSet(code: Int, payload: String): CameraParamResult {
        val reply = session.request(
            code = code,
            payload = payload,
            timeoutMs = 10_000,
            subtype = 2,
        ) { it }
        return when (reply) {
            is MountSession.CmdResult.Ok -> CameraParamResult(
                code = code,
                raw = reply.value.raw.orEmpty(),
                ret = reply.value.int("ret"),
                // SET replies (297/299) carry only `ret:` — success requires an
                // explicit non-negative ret, so a missing/malformed ret must not
                // display as accepted.
                requiresRet = true,
            )
            is MountSession.CmdResult.Timeout -> CameraParamResult(code, sent = false, error = "TIMEOUT", raw = "TIMEOUT")
            is MountSession.CmdResult.ProtocolError -> CameraParamResult(
                code, sent = false, error = reply.message, raw = "ERROR: ${reply.message}",
            )
        }
    }

    /** Trigger a single exposure. */
    suspend fun capture() = session.send(
        Codes.CAM_CAPTURE,
        Codes.CAM_CAPTURE_PAYLOAD,
        Codes.CAM_CAPTURE_SUBTYPE,
    )

    /** Query one parameter index by code. Returns null on timeout/absent key. */
    private suspend fun queryIndex(code: Int, key: String): Int? =
        when (val r = session.request(code) { f -> f.fields[key]?.trim()?.toIntOrNull() }) {
            is MountSession.CmdResult.Ok -> r.value
            else -> null
        }

    private fun firstInteger(raw: String?): Int? = raw
        ?.trim()
        ?.removeSuffix(";")
        ?.toIntOrNull()

    private companion object {
        /** K-1 II settings can answer after the old 2 s global request budget. */
        const val CAMERA_INFO_TIMEOUT_MS = 4_000L
        val FOCUS_JOG_SPEEDS = setOf(0, 1, 2, 4, 5, 6)
        val MANUAL_FOCUS_ADJUSTMENTS = setOf(-4, -1, 1, 4)
        // Task-3 (docs/PROTOCOL.md §3.4.3): APK-observed values only.
        // Control mode: 0=USB take-model, 1=HDMI take-model (SwitchTakeModelDialog).
        val CONTROL_MODES = setOf(0, 1)
        // Interval type: two shoot types (InnerSettingDialog).
        val INTERVAL_TYPES = setOf(0, 1)
        val VIDEO_RECORD_STATES = setOf("0", "1")
        val PHOTO_RECORD_STATES = setOf("0", "1")
    }

}

internal fun parseBenroInfo(
    code: Int,
    key: String,
    frame: dev.openpolaris.core.protocol.ResponseParser.Frame,
): CameraController.Info {
    val raw = frame.raw.orEmpty()
    val index = frame.int("V") ?: frame.int(key) ?: raw
        .trim()
        .removeSuffix(";")
        .toIntOrNull()
    val options = frame["R"].orEmpty()
        .split(',')
        .map(String::trim)
        .filter(String::isNotEmpty)
    val status = when {
        frame.int("ret")?.let { it < 0 } == true -> CameraController.InfoStatus.PROTOCOL_ERROR
        index != null || options.isNotEmpty() -> CameraController.InfoStatus.VALID
        else -> CameraController.InfoStatus.EMPTY_OR_UNAVAILABLE
    }
    return CameraController.Info(
        code = code,
        raw = raw,
        index = index,
        options = options,
        ready = frame.int("RD"),
        status = status,
        detail = if (status == CameraController.InfoStatus.VALID) null else "response contained no usable value/options",
    )
}
