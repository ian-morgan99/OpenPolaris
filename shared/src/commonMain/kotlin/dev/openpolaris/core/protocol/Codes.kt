package dev.openpolaris.core.protocol

/**
 * Polaris command codes — single source of truth.
 *
 * Numeric codes catalogued in `polaris-re-results.md` and confirmed
 * via live gimbal captures and string-corpus analysis. Subtype column
 * lists the firmware request type for that code, where known:
 *
 *   1 = camera parameter setter (single-byte index → key in payload)
 *   2 = stateful camera op / file / system / upgrade / cellular / OMS / handshake
 *   3 = gimbal motion control (legacy guess — see note below)
 *   4 = camera info / long-response (multi-block reads, e.g. image list)
 *
 * **Subtype note (TEST PIN):** `CommandBuilder.build()` hard-codes
 * `REQUEST_TYPE = 2` for every frame to preserve the existing
 * `ProtocolTest` / `CommandTableTest` wire-format assertions:
 *
 *   - `command(PUSH_MODE_STATE)` → `1&284&2&-100#`
 *   - `command(SET_TRACK_AU_STATE)` → `1&531&2&state:1;speed:0;#`
 *   - `command(SET_TRACK_HALF_SPEED)` → `1&536&2&halfSpeed:0;#`
 *   - `command(SET_GOTO_AU_STATE)` → `1&519&2&...;#`
 *
 * The string-corpus analysis flags 531/535/536/519/520/513-549
 * as subtype 3, but the **captured-wire test pin wins**. Use
 * [subtypeFor] if/when we want subtype-accurate frames; the default
 * path stays at 2 to avoid breaking the simulator and the stock-app
 * fingerprint tests.
 *
 * Camera codes (258–311) are marked UNVERIFIED — the stock app
 * builds them dynamically and we have no captured-wire confirmation.
 * Payloads and key names are ground truth from polestar_app strings.
 */
object Codes {
    /** Release safety gate: inferred camera parameter mappings must never hit hardware. */
    const val CAMERA_PARAMETERS_VERIFIED = false

    /** Canonical Benro Connect camera-setting map (v3.0.30 build 240930). */
    object BenroCamera {
        const val SET_ISO = 258
        const val SET_WB = 259
        const val SET_EV = 260
        const val SET_SHUTTER = 261
        const val SET_FOCUS = 262
        const val SET_VIDEO_RECORD_STATUS = 263
        const val SET_PHOTO_RECORD_STATUS = 264
        const val GET_ISO_INFO = 265
        const val GET_WB_INFO = 266
        const val GET_EV_INFO = 267
        const val GET_SHUTTER_INFO = 268
        const val FOCUS_STACK = 270
        const val PANORAMIC = 271
        const val DELAY_SHOT = 272
        const val GET_FNUM_INFO = 275
        const val SET_FNUM = 276
        const val SUN_SHOT = 277
        const val HDR = 280
        const val GET_IMG_FORMAT = 282
        const val PLC = 283
        const val REMOVE_PEOPLE_SHOT = 289
        const val GET_CONTROL_MODE = 296
        const val SET_CONTROL_MODE = 297
        const val GET_EX_TIME = 298
        const val SET_EX_TIME = 299
        const val HOLY_GRAIL = 305
        const val GET_INTERVAL_TYPE = 306
        const val SET_INTERVAL_TYPE = 307
        const val SET_FOCUS_ADJ = 311
        /** Camera liveview ON/OFF (PolarisCMD.SP_SET_CAMERA_PREVIEW). `state:1;` / `state:0;`. */
        const val SET_CAMERA_PREVIEW = 291
        /** Camera liveview state query (PolarisCMD.SP_GET_CAMERA_PREVIEW), empty payload. */
        const val GET_CAMERA_PREVIEW = 292
    }
    // ---- gimbal status / push ------------------------------------------------
    // 0 — session/handshake ret (live 2026-09-01: `0@ret:-1;` first probe, then
    // `0@ret:0;` on retry). Not a real command, but a single byte the gimbal
    // emits on socket open. Kept for completeness; not a Codes.kt constant.
    const val PUSH_MODE_STATE = 284
    const val GET_GIMBAL_POS = 517
    const val PUSH_ROTATE_VECTOR = 518
    /** Live-captured (2026-08-30, gimbal 192.168.0.1): `Tempa<hex16>` — IMU/temp read. */
    const val GET_TEMPERATURE = 525

    // ---- gimbal motion control ----------------------------------------------
    const val GIMBAL_HADJ_SPEED = 513
    const val GIMBAL_VADJ_SPEED = 514
    const val GIMBAL_HADJ_ANGLE = 515
    const val GIMBAL_VADJ_ANGLE = 516
    const val GIMBAL_RADJ_SPEED = 521
    const val GIMBAL_RADJ_ANGLE = 522

    const val SET_GOTO_AU_STATE = 519
    const val SET_AHRS_STATE = 520

    const val POS_RESET = 523
    const val EX_AXIS_STA = 524
    /** Live-captured generic ack: `520@ret:0;#` — used by AHRS on/off and 548 (auto-level en set). */
    const val ACK_GENERIC = 520

    // ---- device info (live-captured, code 780) ------------------------------
    /** Live-captured push: `780@hw:1.1.1.2;sw:6.0.0.54;exAxis:;sv:1;ov: ;#`. The 287
     *  state-dump also includes the same fields. */
    const val DEVICE_INFO = 780
    /** Live-captured state-dump (subtype 2) — base64 fields inside decode to gimbal
     *  password `MTIzNA==` = "1234" and security answer `Q2hyaXN0b3BoZXI=` = "Christopher"
     *  with `securityQ:3`. May batch with other state frames on the same socket. */
    const val STATE_DUMP = 287
    /** Live-captured system format: `282@format:N;#`. */
    const val SYS_FORMAT = 282
    /** Live-captured camera info: `286@manufacturer:...;model:...;state:N;storage:N;photoFormat:N;#`. */
    const val CAM_INFO = 286
    /** Live-captured focus adjust: `311@ret:-1;#` (or ret:0 on success).
     *  Format on send: `mode:<str>;adj:<str2>;` per
     *  PolarisOrderCommunication.java:583 / PolarisCMD.SP_SET_FOCUS_ADJ. */
    const val CAM_FOCUS = 311
    /** Live-captured (2026-08-30 16:58Z re-probe, gimbal 192.168.0.1) — push
     *  variant of 284 PUSH_MODE_STATE. Emits `285@state:N;` unsolicited when
     *  mode changes. Request returns nothing. */
    const val PUSH_MODE_STATE_2 = 285
    /** Live-captured (2026-09-01 11:26Z, gimbal 192.168.0.1) — `300@state:N;`
     *  HDMI output toggle. Adjacent to camera cluster (291 liveview). */
    const val HDMI_OUTPUT = 300
    /** Live-captured (2026-09-01 11:26Z, gimbal 192.168.0.1) — `301@state:N;`
     *  HDMI resolution / mode. Adjacent to camera cluster. */
    const val HDMI_MODE = 301
    /** Camera liveview SET (PolarisCMD.SP_SET_CAMERA_PREVIEW). Sends
     *  `state:1;` to start, `state:0;` to stop. */
    const val CAM_LIVEVIEW_SET = 291
    /** Camera liveview GET (PolarisCMD.SP_GET_CAMERA_PREVIEW). */
    const val CAM_LIVEVIEW_GET = 292
    /** Live-captured video record / SET YAW (PolarisCMD.SP_SET_YAW = 527).
     *  Gimbal emits `527@ret:0;#` on success. */
    const val CAM_VIDEO = 527

    // ---- calibration / star-alignment ---------------------------------------
    const val CALIBRATE_START = 530
    const val SET_TRACK_AU_STATE = 531
    const val YAW_KEY = 532
    const val PITCH_KEY = 533
    const val ROLL_KEY = 534
    const val SET_GIMBAL_POS = 535
    const val SET_TRACK_HALF_SPEED = 536
    const val GET_TILT_STATE = 537
    const val SET_TILT_STATE = 538
    const val GET_DITHER_STATE = 539
    const val SET_DITHER_STATE = 540
    const val GET_LIMIT_STATE = 541
    const val SET_LIMIT_STATE = 542
    const val GET_SETTLING_TIME = 543
    const val SET_SETTLING_TIME = 544
    const val GET_AUTO_LEVEL_EN = 547
    const val SET_AUTO_LEVEL_EN = 548
    const val SET_AUTO_LEVEL_STATE = 549

    // ---- camera (UNVERIFIED — see header) -----------------------------------
    // Subtype 1 (single-byte index → key in payload, e.g. `iso:N;`).
    // Spans 258..311 per the stock app's `camKeyToValue/camValueToKey` switch.
    const val CAMERA_BASE = 258
    const val CAMERA_END = 311

    // Ground-truth payload keys from polestar_app strings:
    // iso, wb, fNum, ev, focus, imgSize, imgFmt, color, shutter, captureMode
    const val CAM_GET_ISO = 258
    const val CAM_SET_ISO = 259
    const val CAM_GET_WB = 260
    const val CAM_SET_WB = 261
    const val CAM_GET_FNUM = 262
    const val CAM_SET_FNUM = 263
    const val CAM_GET_EV = 264
    const val CAM_SET_EV = 265
    /**
     * Code 266 is the white-balance info read on live firmware
     * (`BenroCamera.GET_WB_INFO`): `266@RD:0;V:0;R:Automatic,...;`.
     * It is NOT a capture-state poll — capture lifecycle arrives as
     * unsolicited 264 pushes plus the 773 file event (issue #90).
     * Kept as a deprecated alias so stale callers fail loudly instead
     * of silently polling WB config as capture state.
     */
    @Deprecated(
        "266 is WB config (BenroCamera.GET_WB_INFO), not capture state. " +
            "Capture completion uses 264 pushes + 773 file events (issue #90).",
        level = DeprecationLevel.WARNING,
    )
    const val CAM_GET_STATE = 266
    /** Live-verified shutter release. Shares code 264 with EV reads, but is
     * distinguished by subtype 4 and the capture payload. */
    const val CAM_CAPTURE = 264
    const val CAM_CAPTURE_SUBTYPE = 4
    const val CAM_CAPTURE_PAYLOAD = "state:1;bulb:0;c:-1;"
    const val CAM_GET_FOCUS = 268
    const val CAM_SET_FOCUS = 269
    const val CAM_GET_IMG_SIZE = 270
    /**
     * Code 271 is the panorama workflow (`BenroCamera.PANORAMIC`) per the
     * Benro Connect APK decompile (issue #85), not an image-size setter.
     * Kept as a deprecated alias for simulator/test compatibility only.
     */
    @Deprecated(
        "271 is panorama (BenroCamera.PANORAMIC), not image size (issue #85).",
        level = DeprecationLevel.WARNING,
    )
    const val CAM_SET_IMG_SIZE = 271
    const val CAM_GET_IMG_FMT = 272
    const val CAM_SET_IMG_FMT = 273
    const val CAM_GET_COLOR = 274
    const val CAM_SET_COLOR = 275
    const val CAM_GET_SHUTTER = 276
    const val CAM_SET_SHUTTER = 277
    const val CAM_GET_CAPTURE_MODE = 278
    const val CAM_SET_CAPTURE_MODE = 279
    // 280..299 reserved (other per-camera params)
    // 300..310 reserved (firmware-specific knobs)
    // 311 = focus adjust (CAM_FOCUS, see above)
    // 291/292 = liveview SET/GET (CAM_LIVEVIEW_SET/GET, see above; decompile:
    //          SP_SET_CAMERA_PREVIEW=291 sends state:1/0, SP_GET_CAMERA_PREVIEW=292
    //          queries the current state)

    // ---- file / SD-card management (subtype 2) -----------------------------
    const val FILE_LIST = 770       // enum FILE_TYPE_* (0=all, 1=normal, ...)
    const val FILE_DELETE = 771
    const val FILE_DOWNLOAD_START = 772
    const val FILE_DOWNLOAD_DATA = 773
    const val FILE_DOWNLOAD_END = 774
    const val FILE_SD_STATUS = 775
    const val FILE_SD_FORMAT = 776
    const val FILE_SET_TYPE = 777
    const val BATTERY_STATUS = 778
    const val BATTERY_DETAIL = 779
    const val FILE_THUMB = 781
    const val FILE_THUMB_LIST = 782
    const val FILE_INFO = 783
    // 784/794/795 are UNVERIFIED on production firmware — see
    // docs/FIRMWARE-UPLOAD-AUDIT-2026-09-01.md §2. The on-board install
    // path is SD-card based, not 9090-based. These constants are kept
    // for the experimental DeliveryMode.WIRE controller, gated behind
    // FeatureFlags.firmwareUpload. Do not exercise against a real gimbal
    // without a Benro Connect pcap capture confirming the wire format.
    @Deprecated(
        "UNVERIFIED on production firmware. The on-board install path is SD-card based " +
            "(scp to /app/sd/FwPkt.zip), not 9090-based. See audit §2 and the primary " +
            "path in FirmwareUpdateController. Kept for the experimental WIRE delivery " +
            "mode gated behind FeatureFlags.firmwareUpload.",
        level = DeprecationLevel.WARNING,
    )
    const val FILE_UPLOAD_FW = 784      // UNVERIFIED — see audit §2 "784"
    const val FILE_BACKUP = 785
    const val FILE_RESTORE = 786
    const val FILE_CAM_LIST = 787
    const val FILE_LIST_BY_DATE = 788
    /**
     * DESTRUCTIVE: deletes every file in a category. A single malformed
     * frame (`1&789&2&path:normal/#`) silently wiped 43.5 MB of captures
     * with no Mlog/Clog entry (issue #64). [MountSession] refuses to send
     * this code; there is no legitimate app caller.
     */
    const val FILE_DELETE_ALL = 789
    const val FILE_PROTECT = 790
    const val FILE_UNPROTECT = 791
    const val FILE_QUOTA = 792
    const val FILE_PAGINATE = 793
    @Deprecated(
        "UNVERIFIED on production firmware. Exact payload format (binary vs base64 vs " +
            "raw zip) is unknown. The on-board install reads /app/sd/FwPkt.zip; this " +
            "opcode is a Benro Connect app-private 9090-side channel. See audit §2 and " +
            "the primary path in FirmwareUpdateController. Kept for the experimental " +
            "WIRE delivery mode gated behind FeatureFlags.firmwareUpload.",
        level = DeprecationLevel.WARNING,
    )
    const val FILE_UPLOAD_CHUNK = 794  // UNVERIFIED — see audit §2 "794"
    @Deprecated(
        "UNVERIFIED on production firmware. Role on the on-board state machine is " +
            "unknown (decompile gap). See audit §2 and the primary path in " +
            "FirmwareUpdateController. Kept for the experimental WIRE delivery mode " +
            "gated behind FeatureFlags.firmwareUpload.",
        level = DeprecationLevel.WARNING,
    )
    const val FILE_UPLOAD_END = 795    // UNVERIFIED — see audit §2 "795"
    const val FILE_CAM_RAW = 796
    const val FILE_SCAN_COMPLETE = 797
    const val FILE_RENAME = 798 // placeholder; original 780 collided with DEVICE_INFO
    // ---- WiFi / system / cellular (subtype 2) -------------------------------
    //
    // PR-3 audit (2026-08-31): the decompile of polestar_app places a **cellular
    // block** at 799+ (SP_GET_CELLULAR_STATE, SP_SET_CELLULAR_APN, SP_GET_CELLULAR_IMSI,
    // SP_GET_CELLULAR_IMEI, SP_SET_CELLULAR_COMUSB, SP_GET_CELLULAR_HV) plus a
    // warning-tone get/set at 804/805, and two auto-power-off toggles at 815/816.
    // Our catalog named these as WiFi/system placeholders before the cellular
    // surface was known. Live capture confirms 808/809 (ver/sn) and 810-813
    // (upgrade/reboot/shutdown) behave as we model, so the *behavioural* mapping
    // is correct; only the *names* are wrong. Until a live-capture experiment
    // reclassifies them, both naming schemes coexist below:
    //
    //   799  GET_CELLULAR_STATE     = our old WIFI_BAND  (was unused)
    //   804  GET_WARNING_TONE_STATE = our old WIFI_CONNECT  (corp. only, not live)
    //   805  SET_WARNING_TONE_STATE = our old WIFI_DISCONNECT  (corpus only)
    //   808  SYS_VERSION            = decompile: SP_SOCKET_CLIENT_TYPE  (live-verified)
    //   809  SYS_SERIAL             = decompile: SP_SET_CELLULAR_APN   (live-verified)
    //   810  SYS_FW_UPGRADE         = decompile: (gap)                  (H3 hypothesis)
    //   811  SYS_FW_PROGRESS        = decompile: SP_GET_CELLULAR_IMSI   (audit conflict)
    //   812  SYS_REBOOT             = decompile: SP_GET_CELLULAR_IMEI   (audit conflict)
    //   813  SYS_SHUTDOWN           = decompile: SP_SET_CELLULAR_COMUSB (audit conflict)
    //   814  SYS_TIME               = decompile: SP_GET_CELLULAR_HV     (audit conflict)
    //   815  SYS_TIMEZONE           = decompile: SP_GET_AUTO_OFF_SW     (audit conflict)
    //   816  SYS_LANGUAGE           = decompile: SP_SET_AUTO_OFF_SW     (audit conflict)
    //
    // See docs/PROTOCOL-CODE-AUDIT-2026-08-31.md §4.6 (lines 149-177) for the
    // full reclassification table. PR 5 second half (or a future live-capture
    // experiment) will resolve the 808/809 question.
    const val GET_CELLULAR_STATE = 799
    // audit: decompile's name; was `WIFI_BAND` here until 2026-08-31. Constant
    // 799 is not referenced by CommandTable (which uses 802 GET_WIFI_BAND), so
    // the rename is safe.
    const val WIFI_SCAN = 800
    const val WIFI_LIST = 801
    const val GET_WIFI_BAND = 802 // SP_GET_WIFI_BAND (decompile); ✓ live
    const val SET_WIFI_BAND = 803 // SP_SET_WIFI_BAND (decompile); ✓ live
    const val WIFI_CONNECT = 804
    // audit: decompile says SP_GET_WARNING_TONE_STATE. Corpus-only naming
    // (no live capture). Reclassify when a live-capture experiment confirms.
    const val WIFI_DISCONNECT = 805
    // audit: decompile says SP_SET_WARNING_TONE_STATE (`sw:0/1;`). Corpus-only.
    const val WIFI_STATUS = 806 // (gap in decompile)
    const val WIFI_RSSI = 807   // (gap in decompile)
    const val SYS_VERSION = 808 // ✓ live (`ver:$fwVersion;hw:1;`). decompile: SP_SOCKET_CLIENT_TYPE (resp) — see audit
    const val SYS_SERIAL = 809  // ✓ live (`sn:$serial;`). decompile: SP_SET_CELLULAR_APN — see audit
    @Deprecated(
        "UNVERIFIED on production firmware. No decompile name; H3 hypothesis only. " +
            "Production firmware does not pull bytes from port 9090; install reads " +
            "/app/sd/FwPkt.zip. See audit §1, §2 and the primary path in " +
            "FirmwareUpdateController. Kept for the experimental WIRE delivery mode " +
            "gated behind FeatureFlags.firmwareUpload.",
        level = DeprecationLevel.WARNING,
    )
    const val SYS_FW_UPGRADE = 810   // UNVERIFIED — see audit §2 "810"
    // 810 has no decompile name. The Benro app is hypothesised to send 810
    // as a precondition before dropping FwPkt.zip — see H3 in
    // KNOWLEDGE-SHARE-FOR-PATCHER.md. Production firmware does not pull
    // bytes from port 9090; the install reads /app/sd/FwPkt.zip instead.
    // See docs/FIRMWARE-UPLOAD-AUDIT-2026-09-01.md §1 (production path).
    @Deprecated(
        "UNVERIFIED. Decompile names this SP_GET_CELLULAR_IMSI (a cellular query), " +
            "not firmware progress. Live response `p:N;` is a different shape than " +
            "expected if it were progress. See audit §2 \"811\". Production firmware " +
            "auto-reboots on install success; we don't poll this opcode.",
        level = DeprecationLevel.WARNING,
    )
    const val SYS_FW_PROGRESS = 811 // UNVERIFIED — decompile: SP_GET_CELLULAR_IMSI ⚠ (live: `p:N;`)
    @Deprecated(
        "UNVERIFIED. Decompile names this SP_GET_CELLULAR_IMEI (a cellular query), " +
            "not reboot. Live response `ret:0;` matches a query retcode. See audit §2 " +
            "\"812\". Production firmware auto-reboots on install success; an " +
            "explicit reboot is not part of the verified flow.",
        level = DeprecationLevel.WARNING,
    )
    const val SYS_REBOOT = 812      // UNVERIFIED — decompile: SP_GET_CELLULAR_IMEI ⚠ (live: `ret:0;`)
    @Deprecated(
        "UNVERIFIED. Decompile names this SP_SET_CELLULAR_COMUSB (cellular USB-mode " +
            "setter), not shutdown. See audit §2 \"813\". Shutdown is not part of the " +
            "verified Benro Connect install flow.",
        level = DeprecationLevel.WARNING,
    )
    const val SYS_SHUTDOWN = 813    // UNVERIFIED — decompile: SP_SET_CELLULAR_COMUSB (`usbmode:..;`) ⚠
    const val SYS_TIME = 814        // decompile: SP_GET_CELLULAR_HV ⚠
    const val SYS_TIMEZONE = 815    // decompile: SP_GET_AUTO_OFF_SW ⚠
    const val SYS_LANGUAGE = 816    // decompile: SP_SET_AUTO_OFF_SW (`sw:0/1;`) ⚠
    // ---- OMS (Object Management System) — subtype 2 ------------------------
    //
    // PR-4 audit (2026-08-31, annotate variant): the decompile of polestar_app
    // places an **OMS / firmware-upgrade block** at 817-825. Our catalog named
    // these as buzzer/led/log/handshake placeholders before the OMS surface
    // was known. Live capture confirms the *behaviour* of 822, 823, 824, 825
    // (app-ping ack, app-hello ack, run-state push, task-list push) so the
    // dispatch is correct; only the *names* are wrong. Until a live-capture
    // experiment reclassifies them, both naming schemes coexist below:
    //
    //   817  SYS_BUZZER              = decompile: SP_OMS_ADD                  (live: `en:0/1;`)
    //   818  SYS_LED                 = decompile: SP_OMS_VERSION              (live: `en:0/1;`)
    //   819  SYS_LOG                 = decompile: SP_OMS_UPGRADE_START        (H1 hypothesis: app sends 819 before FwPkt.zip)
    //   820  APP_PASSWORD_INFO       = decompile: SP_OMS_LOAD_UPGRADE_FW_STATE (corpus only)
    //   821  APP_TOKEN               = decompile: SP_OMS_PUSH_UPGRADE_STATUS  (corpus only)
    //   822  APP_PING                = decompile: SP_OMS_PUSH_UPGRADE_PROGRESS (✓ live `ret:0;`)
    //   823  APP_HELLO               = decompile: SP_OMS_BAT_STATE            (✓ live `ret:0;`)
    //   824  OMS_RUN_STATE           = decompile: SP_OMS_RUN_STATE            (✓ live `state:0;`) — both agree
    //   825  OMS_TASK_LIST           = decompile: SP_UPGRADE_RESULT_EXIT       (✓ live `count:N;...;name:X;`)
    //
    // See docs/PROTOCOL-CODE-AUDIT-2026-08-31.md §4.6 (lines 179-198) for the
    // full reclassification table.
    const val SYS_BUZZER = 817
    // audit: decompile says SP_OMS_ADD (4th OMS-related constant in the
    // decompile, not 1st). Our `SYS_BUZZER` name comes from the live-capture
    // payload `en:0/1;` (a buzzer-enable toggle). Reclassify when a live
    // experiment confirms the decompile's reading.
    const val SYS_LED = 818
    // audit: decompile says SP_OMS_VERSION. Our `SYS_LED` name comes from
    // the live-capture payload `en:0/1;` (an LED-enable toggle). Conflict
    // is unresolved; payload shape is the deciding evidence today.
    const val SYS_LOG = 819
    // audit: decompile says SP_OMS_UPGRADE_START. The Benro app sends
    // 819 (`type:N;`) before dropping a firmware bundle, so it likely is
    // the upgrade trigger — see H1 in KNOWLEDGE-SHARE-FOR-PATCHER.md. Live
    // capture of the payload would close this.
    const val APP_PASSWORD_INFO = 820
    // audit: decompile says SP_OMS_LOAD_UPGRADE_FW_STATE. Our
    // `APP_PASSWORD_INFO` name is corpus-only; no live capture on the
    // gimbal as of 2026-08-31.
    const val APP_TOKEN = 821
    // audit: decompile says SP_OMS_PUSH_UPGRADE_STATUS. No live capture
    // confirms either naming.
    const val APP_PING = 822
    // audit: decompile says SP_OMS_PUSH_UPGRADE_PROGRESS. ✓ live
    // (`ret:0;` ack in SimulatedProtocolTest.appHandshakeFlow). Behaviour
    // is unambiguous; the *name* is the only question.
    const val APP_HELLO = 823
    // audit: decompile says SP_OMS_BAT_STATE. ✓ live (`ret:0;` ack).
    //
    // Wire semantics: fire-and-forget. The gimbal acks with `1&823&2&...;#`
    // but never publishes a follow-up frame on this code, so blocking
    // on the ack buys nothing. MountSession.authenticate() uses sendOnly()
    // rather than request() for this code. Tests that rely on _frames being
    // 823-free after a connect() must drain the reader first (runCurrent
    // or equivalent) — the ack is published to _frames StateFlow and would
    // otherwise race a later publishFrameForTest.
    const val OMS_RUN_STATE = 824
    // ✓ live (`state:0;` push). Both namings agree: our OMS_RUN_STATE
    // and decompile's SP_OMS_RUN_STATE.
    const val OMS_TASK_LIST = 825
    // audit: decompile says SP_UPGRADE_RESULT_EXIT. Our `OMS_TASK_LIST`
    // name comes from the live-captured payload shape
    // (`count:N;id:N;state:N;name:X;` — see TaskList.fromFrame). The
    // decompile's *exit* reading is the one we have not been able to
    // reconcile. ✓ live (SimulatedProtocolTest.omsTaskList).
    const val SP_TEST = 526
    /** Live-captured (2026-09-01 11:26Z, gimbal 192.168.0.1) — `826@state:0;`
     *  on request. Benro-app-only (not in firmware string corpus). Adjacent
     *  to OMS cluster (822-825). Unknown semantics — added so the wire
     *  envelope is captured; pending audit against BenroPolarisPatcher
     *  fork branches (e.g. attachment-plan-follow-up). */
    const val SP_826 = 826

    // ----------------------------------------------------------------------
    // Subtype lookup. Defaults to [REQUEST_TYPE] (= 2) for any unknown code,
    // which is what the captured wire frames in ProtocolTest / CommandTableTest
    // assert for codes 284, 519, 531, 535, 536.
    //
    // The RE table flags gimbal-motion codes (513..549) as subtype 3, but
    // **the test pin wins** — see header comment. If a future test demands
    // subtype 3, switch [REQUEST_TYPE] is the wrong knob; introduce a new
    // `commandWithSubtype(code)` and route that through [subtypeFor].
    // ----------------------------------------------------------------------
    fun subtypeFor(code: Int): Int = when (code) {
        // Camera parameter setters (single-byte index → key)
        in 258..278 -> 1
        // Image format / long-response
        282, 286 -> 4
        // Benro Connect's SLOW application controls use the motion subtype.
        // This is exposed only through commandWithSubtype(); the legacy
        // command() helper remains pinned to subtype 2 for existing callers.
        YAW_KEY, PITCH_KEY, ROLL_KEY -> 3
        else -> REQUEST_TYPE
    }
}

/** Literal payload used when a command carries no content. */
const val EMPTY_CONTENT = "-100"

/**
 * Default request type written into every wire frame by
 * [CommandBuilder.build]. Pinned to `2` to keep all existing test
 * wire-format assertions (e.g. `1&284&2&-100#`) green.
 */
const val REQUEST_TYPE = 2
