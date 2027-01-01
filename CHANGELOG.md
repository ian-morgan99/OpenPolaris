# Changelog

All notable changes to OpenPolaris are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.1.20] - 2027-01-01

- Linux retries an unavailable Bluetooth device with discovery and connection
  in one Bluetooth session. A dropped link still allows Wi-Fi time to start.
- After verifying the default mount route, the desktop bridge opens control
  automatically. Connected clients send a radio keepalive every 30 seconds.
  Force Awake remains opt-in and its alignment status is shown separately.

- **Compact Astro mission controls now use task-sized phone surfaces.** When
  advanced controls are opened, Status, Target, Motion, Runs and Prepare are
  selected through small graphic chips and only the active family is rendered.
  Desktop continues to show the complete expanded Astro workspace, with no
  control, gate or evidence semantics removed.

### Changed
- **Capture completion now waits for the camera's terminal idle edge.**
  Native, Astro WebUI and programme capture remain pending after a positive
  lifecycle and file-publication event until the post-capture 264 state-0 edge
  arrives. This mirrors the Benro Connect lifecycle and prevents a sequence
  from firing its next shutter while the camera is still processing. The HTTP
  bridge acknowledgement remains queue evidence only.
- **Compact phone callouts and Tonight cards now use less chrome.** The mobile
  callout header/body insets are tighter, Tonight sky cards use compact spacing
  and typography, and desktop-only full-width Astro actions no longer expand
  into full-row phone controls. Graphic actions retain their semantic names.
- **Video 263 commands are now session-safe and single-flight.** A pending
  start/stop disables the opposite action and rejects a second command; a
  disconnect cancels it, and an unconfirmed echo leaves video state unknown
  instead of preserving a stale Recording/Stopped claim.
- **Compact phone Slew callouts now show one control family at a time.**
  The overflow/legacy Slew surface uses the same GoTo/SLOW selector as the
  primary phone workspace, so opening it no longer stacks both long panes into
  one scroll surface. Desktop keeps the expanded GoTo + SLOW layout.

- **Observation programmes now have durable, endpoint-bound recovery.**
  The exact planner steps and confirmed-step cursor are journaled separately from
  the saved mount marker. Paused programmes can be explicitly recovered after
  reconnecting to the same endpoint; interrupted or ambiguous runs remain
  outcome-unknown and cannot be resumed blindly. Mobile and desktop expose
  Recover and Discard actions without changing the live capture safety gates.
- **SLOW replacement validation now preserves the last possible target.**
  Delayed stale drafts are rejected before field validation, so an invalid
  older UI event cannot fault a newer active correction. An invalid newer
  replacement records the last acknowledged request and requires explicit STOP
  recovery; the unsent invalid draft is never presented as the physical target.
  The qualified transport gate and desktop/mobile SLOW surfaces are unchanged.
- **Compact phone Settings now separates Health and Flags.** The evidence
  report and feature-gate list no longer stack into one long mobile surface;
  each gets its own graphic-selected tab, and the Day-to-day flag group starts
  collapsed on phones. All flags, build identity, descriptions and destructive
  confirmations remain recoverable; desktop remains expanded.
- **Compact phone status and Slew surfaces now avoid duplicate scrolling.**
  The always-visible status strip is one dense graphic-action row, and the
  mobile Slew callout switches between GoTo and SLOW instead of stacking both
  long control families in one scroll surface. Full action names remain in
  accessibility semantics and desktop still shows the expanded controls.
- **Compact phone mission status is now shorter and more visual.** The
  connection-health row uses the small connection graphic, and the readiness
  line reports only READY n/m or NEXT <check> on the initial surface.
  Full health detail and the explanatory readiness summary remain available
  through the existing details affordances and accessibility state semantics.

- **Qualified SLOW now has a production positive-acknowledgement sender.**
  Source-aligned 532/533/534 requests use the shared MountSession demux,
  require ret:0, classify rejection and protocol failures, and quarantine
  timed-out response codes so late frames cannot be applied to a later command.
  The capability record remains unqualified and the feature flag remains off.

- **Direct AP and Home Wi-Fi endpoints are remembered separately.** Switching
  modes restores that mode's host and control port. Home Wi-Fi uses ordinary
  LAN routing and never invokes Direct AP Bluetooth wake, scan or bridge
  actions; control and preview endpoint evidence remain independent. This
  improves station-LAN setup without claiming hardware listener or mesh
  qualification.

- **Compact phone Camera is now capture-first.** Phones keep camera
  attachment, release mode, normal capture, native/Astro M/B controls, Bulb
  stop, latest publication and Gallery review in one short command deck.
  Camera settings, timeline, intervalometer, programmes and longer diagnostic
  copy remain behind Details; existing capture-kind, acknowledgement,
  lifecycle/file evidence and no-blind-retry safety gates are unchanged.

- **Compact phone SLOW is now a short command deck.** Phones show the
  live qualification/acknowledgement summary, axis and speed graphics, hold
  directions and STOP ALL first. Detailed telemetry, qualification evidence,
  keyboard help and calibration remain behind one Details action; desktop keeps
  the full safety and telemetry surface unchanged.

- **Compact phone callouts now use a near-full-screen shell.** Advanced
  Connection, Motion, Camera, Preview, Guide, Settings and other overflow
  panes keep one bounded scroll region but reclaim the default dialog title,
  action and inset chrome on phones. A small graphic close control remains
  accessible; desktop and tablet keep the existing labelled dialog behavior.

- **Compact phone capture timeline is now summary-first.** Gallery shows the
  four most recent lifecycle entries by default and exposes the remaining
  bounded evidence through a small Details graphic. Desktop keeps eight entries;
  capture stage labels and publication/unknown-outcome evidence are unchanged.

- **Compact phone firmware steps use tighter vertical rhythm.** The three
  paged firmware steps reduce internal spacing on phones to remove avoidable
  scrolling while retaining warnings, checksum controls, upload progress and
  recovery copy. Desktop spacing is unchanged.

- **Compact phone firmware workflow copy is shorter without hiding safety.**
  The destructive CRC/bricking warning, feature-gate state, selected bundle,
  hash field and upload/progress actions remain visible; step labels, delivery
  descriptions, the MD5 placeholder and SSH host field are shorter on phones.
  Desktop keeps the fuller explanatory copy and all firmware gates are unchanged.

- **Compact phone preview is now summary-first.** The live frame, age,
  no-camera/stream state, fullscreen and overlay toggles stay visible, while
  static local-aid explanation and endpoint details are behind a small
  graphic-backed Details action. Histogram/focus-wait output and dynamic
  errors remain visible when active; desktop preview behavior is unchanged.

- **Compact Guide is now summary-first on phones.** The phone Guide opens with
  a short list of manual sections and a graphic-backed Read manual action;
  the complete bundled manual remains available on demand. Desktop keeps the
  full manual open and resource/error handling is unchanged.
- **Compact helper and system panes are now summary-first on phones.** Astro
  helper state, Wi-Fi state and reboot/shutdown gate state remain visible while
  their longer control rows are behind small graphic-backed Details actions.
  Desktop keeps the expanded controls and all feature gates, confirmation
  dialogs and hardware safety semantics are unchanged.
- **Compact Evidence Centre is now summary-first on phones.** Route, mount,
  camera and capture health stay visible with a graphic-backed Details action;
  build identity, capability gates, capture timeline and endpoint diagnostics
  remain recoverable without forcing a long initial scroll. Support-bundle save
  remains directly reachable, and desktop keeps the full evidence surface.
- **Compact Settings is now summary-first on phones.** Feature-flag descriptions
  and advanced flag rows are collapsed by default; the visible rows retain
  label, safety classification, ON/OFF state and the compact switch. A small
  graphic-backed details action restores the descriptions, while desktop keeps
  the full explanatory surface.
- **Compact GoTo is now core-first on phones.** Coordinate entry, mode selection,
  Slew, Cancel and Reset remain visible; plate solve, star alignment and
  auto-level are behind one small graphic-backed More tools disclosure.
  Desktop keeps the complete labelled workspace and all motion/safety semantics
  are unchanged.

- **The compact phone Control destination is now a two-surface command deck.**
  Position, tracking, half-speed and AHRS state stay visible; fast jog and SLOW
  are selected with small graphic-backed tiles instead of being stacked in one
  long scroll. The PC layout remains expanded with both surfaces visible.
  Hold-to-move, release-to-stop, motion ownership, acknowledgements and all
  qualification gates are unchanged.

- **Mobile workspaces now use a compact command-deck hierarchy.** The Gallery
  callout shows one of Latest, Astro WebUI or SD card at a time on phones
  instead of stacking all three scroll-heavy surfaces. Tonight opens with a
  Sun/Moon at-a-glance row and keeps twilight, catalog and target lists behind
  one details action. Static explanatory prose is suppressed in compact mode
  while dynamic state, errors and safety warnings remain visible. Small line
  graphics remain visually compact while their selectable action boundaries stay
  separate from the painted symbol; desktop labels and accessibility names are
  unchanged.

- **The compact Astro WebUI gallery is now summary-first.** Phones keep the
  current Astro/media state and the primary gallery refresh visible, while
  status readback, export lifecycle and secondary diagnostics sit behind one
  accessible details action. Media rows use the filename and bounded size on
  one line, with the full path still available through the image/action
  semantics; selected previews are shorter on phones. Desktop keeps the full
  metadata and expanded diagnostics.

### Fixed
- **Resident Astro WebUI programmes now participate in shared motion ownership.**
  Enabled timelapse, panorama, HDR, focus, solar, PLC and path-lapse starts
  reserve `MotionOwner.PROGRAMME` before dispatch. SLOW, GoTo, fast jog,
  alignment and fine-rate owners cannot start concurrently. Cancel, STOP ALL
  and disconnect settle the owner only after the cancel acknowledgement and a
  fresh `/api/prog` `kind=none` readback; ambiguous transport outcomes remain
  faulted and do not silently release motion. No live SLOW transport or new
  Astro write gate was enabled.
- **Connection health is now summary-first on compact phones.** The phone
  surface keeps the endpoint, route, control/preview health, failure class and
  primary connection actions visible, while host/port detail, failure guidance,
  Bluetooth evidence and Astro link diagnostics remain behind a compact Details
  disclosure. Desktop keeps the full diagnostic surface and no route, wake,
  reconnect or safety semantics changed.
- **Camera is now summary-first on compact phones.** Camera identity,
  attachment state, release mode, qualification state, primary capture, native
  Bulb and Astro WebUI M/B controls remain visible; readback, setting steppers,
  intervalometer/programme preview and focus/video controls are reachable behind
  a small Camera details disclosure. Desktop remains expanded and capture,
  unknown-outcome and safety semantics are unchanged.
- **Compact phone gallery and SD-file lists are now summary-first.** Phone
  layouts show a bounded first set of media/file rows and expose the remaining
  rows through a small graphic-backed disclosure; desktop keeps the full
  visible list. Paging, preview/full-file actions, export, protection and
  deletion semantics are unchanged.
- **Mission and Astro controls are now summary-first on compact phones.** Phones
  show the next readiness action and keep the full resident Astro WebUI,
  preparation checks and readiness rows behind the existing More controls
  disclosure. Desktop remains expanded; action routes, accessibility names and
  all qualification/safety gates are unchanged.
- **Mobile Slow Motion is now summary-first.** Phones show a one-line
  qualification/acknowledgement/owner summary and keep fine-rate evidence,
  calibration prose, keyboard detail and full recovery guidance behind one
  Details disclosure; desktop remains fully labelled. Hold/release and STOP
  semantics are unchanged.
- **Fine-rate rehearsal now serializes versioned target updates safely.** A
  newer positively acknowledged request can replace the active target, while
  delayed stale UI events cannot fault or replace it. Rejected or ambiguous
  replacements retain an explicit-stop/recovery boundary; no live firmware
  adapter or transport route is enabled.
- **Astro Mission readiness now consumes resident readback evidence.** The
  ordered mission flow no longer hard-codes focus as unknown and guiding as
  inactive: a completed resident autofocus run with a best step can mark focus
  evidence ready, and the resident guide readback distinguishes active,
  inactive and not-read states. No write route or hardware readiness claim is
  added.
- **Compact SLOW and fast-jog hold controls now lose the oversized button
  container on phones.** The phone path keeps the existing press/start,
  release/stop, focus-loss stop, keyboard and accessibility semantics but uses
  a graphic-only semantic surface; desktop and labelled controls retain their
  normal Material button path.
- **Compact phone dialogs now use small graphics for secondary actions.**
  Reconnect-forget, feature-flag confirmation, reboot, shutdown and SD-format
  dialog actions keep explicit safety copy and full accessibility descriptions,
  but replace oversized phone text-button chrome with small graphics. Desktop
  dialogs retain their labelled actions; no destructive action or safety gate
  changed.
- **Phone overflow menus now use compact graphic rows.** The More controls
  menus use 26 dp rows with small line graphics and full accessible names on
  compact layouts; desktop keeps the native labelled Material menu items.
- **Firmware delivery radio indicators now stay compact on phones.** The
  verified SSH and unavailable wire choices retain their descriptive text and
  radio semantics, but the phone indicator uses a small custom graphic instead
  of Material3's oversized radio control. Desktop keeps the native control.
- **Astro programme forms now use compact phone field rows.** Lapse and
  panorama parameters pair into two-column phone rows with short labels while
  desktop keeps the full-width fields and full labels. The complete field name
  remains in semantics, so the smaller visual label does not hide meaning from
  accessibility or keyboard users; programme preview/start safety and write
  gates are unchanged.
- **Fifth compact phone density pass reduces the remaining visual scale.** Compact line graphics are now 6 dp, graphic actions use an 18 dp footprint, selector tiles use 16 dp, compact switches use a 24x16 dp visual, single-line fields cap at 40 dp and the primary destination row is 18 dp. The mission readiness next-action and overflow menu now use graphic-first mobile affordances; desktop labels and accessibility descriptions remain intact.
- **Compact navigation no longer inherits Material text-button chrome.** The
  phone destination row, unavailable-feature close action and callout close
  action now use small graphics with tab/button semantics and full
  accessibility names; desktop labels and action behaviour are unchanged.
- **SLOW session evidence now resets at each new lease.** Scheduler history is cleared so the first point of a fresh session is emitted even when it matches the prior rung, and command/ack telemetry cannot present a previous session's positive acknowledgement as current.
- **Rolling releases now publish atomically from one verified generation.** Android and Windows jobs stage artifacts named with the source SHA; a final publish job verifies the required APK/EXE/ZIP set, emits a source-and-hash manifest, moves `latest` only after both builds pass, removes stale assets and verifies the published tag/manifest.
- **Phone micro-density pass removes the remaining control chrome.** Compact action footprints are now 20 dp, graphic-backed selectors are 18 dp, switches use a 30x20 dp custom track, the primary navigation row is 20 dp, and single-line fields cap at 44 dp when they have no supporting copy. Alignment-star results use compact ellipsised text rows because the name remains important; full accessibility descriptions and desktop labels are preserved.
- **Compact phones now disclose verbose SLOW diagnostics behind a small Details graphic.** The Motion dock keeps axis selection, Direction A/B hold controls, STOP ALL, speed levels and rotation controls visible; fine-rate readiness, calibration, keyboard guidance and scheduler trace remain fully reachable without dominating the phone surface. Desktop stays expanded and the live transport/safety gates are unchanged.
- **Astro Mission advanced controls now collapse on compact phones.** Resident status, solve, target/alignment and prepare readiness stay visible, while focal, limits, guide, autofocus, session, programme and advanced composer controls sit behind a small graphic-backed More controls disclosure. Desktop remains expanded and all phone actions retain full accessibility names.
- **SLOW Motion now has a bounded event timeline.** The shared controller records command attempts, positive acknowledgements, rejected/unknown outcomes, stop requests/results and explicit recovery in a 12-event history. Phone users get a compact graphics-backed Events toggle; PC shows the same evidence with fuller labels. Untimed stop/recovery events remain sequence-ordered rather than being given invented wall-clock ages; the live SLOW gate is unchanged.
- **SLOW Motion now exposes bounded command and acknowledgement evidence.** The shared controller records the last non-no-op point, its command age, explicit positive acknowledgement age and rejected/unknown outcome; the Motion pane shows this on phone and PC and explicitly instructs recovery instead of retrying an unknown result. The live SLOW transport gate remains closed until physical qualification.
- **Phone choice controls now collapse to compact graphics or short aliases.** Compact selectors no longer fall back to full Material3 text chips on narrow screens: connection, tracking, Astro/programme, slow-motion axis/speed and preview choices use 20 dp semantic tiles, while desktop keeps the full labels. The native switch now uses a small custom 26x14 dp visual track inside a 36x24 dp accessible target, avoiding the oversized Material3 switch chrome without weakening keyboard or screen-reader semantics.
- **Home-LAN connection failures now retain a typed diagnostic class.** The endpoint health surface distinguishes TCP refusal, timeout, unreachable routing, protocol/handshake and authentication failures while preserving the exact failure detail; no class is treated as a successful control session.
- **Destructive mount and SD-card action triggers now use compact graphics on phones.** Reboot, shutdown and format confirmation entry points retain explicit desktop labels and full semantic descriptions while avoiding oversized Material button chrome in the compact layout.
- **Single-line phone fields now use a compact sizing boundary.** All shared outlined fields route through a phone-only 48 dp cap when they have no supporting copy; desktop keeps Material3's standard field size, and fields with help/error text remain uncapped to avoid clipping.
- **Media and coordinate selectors now collapse to small labelled graphics on phones.** Astro WebUI gallery categories, SD-file categories and GoTo coordinate-mode selectors retain full desktop labels and explicit accessibility descriptions, while compact layouts avoid oversized text-button chrome.
- **Video and photo record-status timeouts now preserve delivery uncertainty.** For source-aligned 263/264 subtype-2 commands, a timeout or protocol error after frame dispatch reports sent=true but accepted=false; only pre-send rejection reports sent=false. This prevents an operator or recovery path from retrying a possibly active camera transition as if nothing was sent.
- **Preview control now distinguishes a transport write attempt from acknowledgement.** A post-write timeout or disconnect for the Astro WebUI-aligned 291/292 command remains delivery-unknown and cannot be retried as if unsent; a pre-send not-connected rejection remains explicitly unsent. The exact subtype and state/ret contract is unchanged.
- **Remaining secondary phone controls now use the compact graphics boundary.** Mission next-action links, mount Wi-Fi connect/disconnect actions and the reconnect dialog's Different mount action retain full desktop labels but render as small, labelled graphics on compact phones. The irreversible Forget action remains explicit text.
- **Qualified SLOW transport now requires an explicit positive acknowledgement sender.** A socket write is no longer treated as a successful 532/533/534 operation; the default production sender is absent, and the Motion surface reports that blocker even if a capability record is supplied. The fake-head integration now models strict ret:0 acknowledgements, while live hardware qualification remains closed.
- **Reconnect progress and admission actions now collapse on phones.** The
  in-flight Cancel and validated Reconnect actions use small graphics with full
  content descriptions, while irreversible marker removal remains explicitly
  textual. Desktop keeps the familiar labels.
- **Secondary mobile actions now collapse to accessible graphics.** Password
  confirmation, endpoint-health navigation, firmware pick/clear/upload and
  firmware step navigation use the same compact graphic/text boundary: phones
  keep small graphics plus full content descriptions, while desktop preserves
  familiar text labels. Contract tests cover stable tags and labels.
- **Capture admission now preserves raw camera readiness failures.** A fresh
  shutter INFO preflight refuses -2110, timeout and partial-readback states
  before any 264 shutter write, while the user-visible failure retains the
  bounded raw response. Deterministic coverage also proves reconnect recovery
  can complete a later capture; live K-1 II/K-3 III qualification remains
  open.
- **Camera readback issue #101 now has deterministic regression coverage.**
  A 2.5-second shutter INFO reply is accepted within the camera-specific
  4-second budget; empty WB and missing EV responses retain last-good values
  while exposing per-field unavailable status; repeated refresh calls cannot
  overlap. This validates the software contract only; named-camera hardware
  acceptance remains open.
- **Further compact phone pass reduces the remaining visual chrome.** Compact
  graphic actions are now 24 dp with 8 dp line graphics, selector tiles are
  20 dp, the phone destination row is 24 dp, and native Material switches are
  scaled to 72% only in compact mode. PC controls retain their labelled
  desktop sizing; icon-only phone actions keep full content descriptions and
  state semantics.
- **Follow-up mobile density pass makes the phone shell smaller again.** Compact action footprints are now 28 dp, graphic-backed state selectors use a 24 dp visual tile with 10 dp line graphics, the primary destination row is 28 dp, and compact pane/card spacing is reduced. Desktop remains labelled and 48 dp; icon-only controls retain content descriptions and state semantics.
- SLOW qualification metadata is now versioned and fail-closed. A bounded schema-1 manifest validates exact device/source identities, evidence-bundle provenance and every safety gate without enabling live transport; the shipped capability record remains unqualified until controlled evidence is promoted.
- **Third compact pass makes the phone shell materially smaller.** Phone actions now use 12 dp line graphics in a 32 dp footprint, the primary destination row is 32 dp high, and Track/½-speed/AHRS/fine-correction state controls become icon-only on compact screens with explicit accessibility names. Material3 phone interaction-size expansion is bounded to the same compact scale; desktop remains 48 dp with full labels.
- **Preview now has an explicit fullscreen surface.** The live frame can expand into a bounded, dismissible black presentation surface on phone and desktop; frame age and an accessible exit action remain visible, while the preview transport, overlays and camera state are unchanged.
- **Phone controls are now genuinely compact.** Icon actions render a 16 dp
  line graphic in a 40 dp phone control footprint (48 dp is retained on the
  wider desktop rail), while text selectors use a 30 dp compact chip. Full
  labels remain available on PC and every icon-only action retains an explicit
  accessibility description.
- **Native capture failures now fail closed.** Ordinary captures treat camera state `-110` as terminal without emitting a generic `264/state:0` cleanup or exposing Bulb stop; known transient `-1005` remains non-terminal and later lifecycle/file evidence can still complete the capture. Late stop-shaped or stale file events are ignored after failure.
- **Remaining mobile Astro and programme actions now use compact graphics.**
  Solve, GoTo, autofocus, session/tracking, resident-programme, Astro composer,
  observation-programme and intervalometer actions keep explicit accessible
  descriptions and 48 dp touch targets on phones; PC retains the full labels.
  Preview/start and motion/capture safety wording remains available through
  the labelled desktop surface and the surrounding mobile status text.
- **Phone action icons no longer inherit desktop width modifiers.** Compact
  ResponsiveActionButton controls now keep their 48 dp graphic hit target even
  when the desktop layout uses full-width recovery/prepare actions or weighted
  Apply/Cancel controls. Desktop labels and layout are unchanged.
- **GoTo, alignment and recovery actions now use the same compact graphic
  boundary.** Phone controls retain 48 dp touch targets and descriptive labels
  for accessibility; PC keeps the familiar text actions.
- **Astro WebUI gallery actions now scale down on phones.** Gallery/status
  refresh, thumbnail/full-file reads, and Save copy/Share use small graphics
  with explicit accessible descriptions on compact layouts; PC keeps the
  labelled actions and the media/export lifecycle is unchanged.
- **SD file navigation and configured file actions now use compact graphics on
  phones.** Refresh, paging, protect/unprotect and delete retain explicit
  accessible descriptions; PC keeps the labelled controls, while destructive
  format remains deliberately textual.
- **Astro helper actions now stay compact on phones.** Refresh, settling Apply,
  and auto-level Run/Refresh use small graphics with accessible descriptions;
  PC retains the labelled controls and all feature gates remain unchanged.
- **System time, timezone, language and WiFi scan actions now use compact phone
  graphics.** Explicit descriptions preserve their meaning; reboot, shutdown
  and WiFi connect/disconnect remain textual safety actions.

- **Connection, Tonight and Astro helper actions now stay compact on phones.**
  Connect/wake/bridge, support-bundle save, Astro status/solve/site/programme
  refresh, local compass helpers, focal/site helpers, panorama interval and
  catalogue Slew actions use small graphics with explicit descriptions; PC
  retains labels and motion/capture/destructive actions retain visible safety
  text.

- **Solar, PLC and path-lapse helper controls now use compact phone graphics.**
  Local solar-window fill, live-pose/waypoint capture and list clearing keep
  explicit accessible descriptions; PC retains labels, while preview/start
  actions keep their visible safety wording.

- **Astro readback actions now use compact phone graphics.** Travel-limit,
  guiding, autofocus and run-state refreshes plus resident mount-position
  readback retain explicit descriptions; safety state and motion/capture
  actions remain visibly textual.

## [0.1.19] - 2026-10-09
### Fixed
- **A failed wake no longer reports success.** `bluetoothctl connect` exits
  `0` for a mount it never reached: measured on 2026-10-09 against a powered-off
  mount, it printed only `Attempting to connect to …` and exited `0`. The wake
  path judged the pulse by that exit status, so it reported `woke
  polaris_d13e86` for a pulse that was never delivered, and the bridge then
  waited out its entire link budget for an access point that had never been
  woken — which is what "the desktop shortcut didn't connect" looked like from
  the outside. Success is now read from the `Connected: yes` marker on stdout,
  the only signal that does not lie in both directions (the *successful* path
  then aborts locally and exits non-zero). The connect is also bounded by
  `--timeout`, without which `bluetoothctl` returns before the link resolves and
  the marker could never be observed.
- **`bridge --wake` no longer dumps a stack trace for a sleeping mount.** A
  powered-down or deep-sleeping mount is an expected outcome; it now prints the
  reason and exits `1`, in plain and `--json` output alike.

## [0.1.18] - 2026-10-09
### Added
- **Branded desktop application icon.** The Windows / macOS / Linux native
  distributions now ship a custom OpenPolaris icon (compass + Polaris motif)
  instead of the jpackage default: `openpolaris.ico` (Windows),
  `openpolaris.icns` (macOS) and `openpolaris.png` (Linux) are wired into
  `nativeDistributions`, the Inno Setup desktop/Start-Menu shortcuts point at
  the bundled `.ico`, and the Compose window sets a matching taskbar / title-bar
  icon at runtime. Source art lives in
  `desktopApp/src/jvmMain/resources/META-INF/`.
### Fixed
- **The desktop app can wake a sleeping mount again.** The Bluetooth wake had
  become unreachable in practice: the GATT wake pulse was gated on first
  *discovering* the mount by scan, but the Polaris is not advertisable in
  either state it needs waking from — asleep its BLE radio is powered down
  with the AP, and awake it stops advertising once a client is connected. Both
  were measured on 2026-10-08 (an 8 s scan returned no `polaris_` device while
  its AP was up and associated). Discovery therefore always failed, the pulse
  was never sent, and the bridge fell through to a saved profile a sleeping
  mount cannot satisfy — while Benro Connect, which simply connects to a known
  address, woke it instantly. Wake now resolves the address from configuration,
  then a persisted last-known-good address (`~/.config/openpolaris/known-ble-address`,
  written after a successful wake), then the BlueZ device cache, and scans only
  when none of those know the mount; `tools/bridge --wake` follows the same
  order. A BlueZ `le-connection-abort-by-local` is now treated as an issued
  pulse, because the link really is opened and it does wake the AP.
- **Waking no longer gives up before the mount's AP has had time to appear.**
  The AP was measured taking ~31 s to come on the air after the wake pulse
  (the repo's own hardware-verified `wake-and-probe.sh` polls for 60 s), but
  the bridge allowed a 2 s settle plus a fixed 15 s link wait, so a healthy
  wake was reported as "Link never came up — is the gimbal powered on?". After
  a wake the bridge now retries profile activation — which cannot succeed while
  the SSID is not yet broadcast — and waits up to 90 s for the link. The short
  single-attempt path is kept when nothing needed waking.
- **Wi-Fi bridge policy route no longer fails with "Operation not permitted".**
  `ip rule add/del` and `ip route add/del` need `CAP_NET_ADMIN`, which the
  desktop app does not run with, so the "Installing policy route" step of the
  one-tap bridge always failed. `SystemProcessRunner` now escalates exactly
  those mutating `ip` subcommands via non-interactive `sudo -n`; a scoped,
  passwordless sudoers drop-in (`scripts/sudoers/openpolaris-network`,
  installed by `scripts/install-network-sudoers-rule.sh`) covers only the
  bridge's own `192.168.0.0/24` rule/route invocations. Read-only `ip … show`
  calls and all other commands (`nmcli`, `bluetoothctl`) stay unprivileged,
  and a permission failure registering the cosmetic `polaris-wifi` table name
  in `/etc/iproute2/rt_tables` no longer aborts the bridge (the numeric table
  id is used for every real `ip` call).
- **Desktop Bluetooth and Wi-Fi bridge errors are now reported accurately.**
  A Bluetooth wake that cannot connect to the Polaris no longer claims success;
  bridge activation also stops on saved-profile or policy-route failure rather
  than reporting the mount Wi-Fi as ready. (Its companion change also made an
  undetected device a hard wake failure, which turned out to make the wake
  pulse unreachable — corrected by the first entry above.)
- **Firmware uploads no longer hang indefinitely after SSH progress stops.**
  The upload now fails after 30 seconds without reported byte progress,
  terminates the stalled transfer, explains that the Wi-Fi link should be
  checked, and retains the selected bundle for retry.
- **Firmware upload again honours the optional MD5 field.** An empty
  expected-MD5 field was incorrectly rejected before upload despite its
  "optional" label. Blank or null values now skip verification; any
  supplied checksum is still required to be 32 hexadecimal characters
  and must match the selected bundle before it is uploaded.

## [0.1.17] - 2026-09-14

### Added
- **Android firmware delivery over SSHJ (no `ssh` binary needed).** The APK now
  ships a pure-JVM SSH client (SSHJ) so the firmware pane can push `FwPkt.zip`
  onto the gimbal's SD card (`/app/sd/FwPkt.zip`) and run the post-delivery
  probes (free-space pre-flight, extraction check, `sync; /sbin/reboot`) with
  no `ssh`/`scp` binary on PATH. The stock Polaris dropbear sshd allows root
  with an empty password, so a stock unit needs no key setup.

  This is the **ZIP-at-root + code-783-extract** route: the raw ZIP is staged at
  `/app/sd/FwPkt.zip` and the on-board watcher extracts it at boot. It is a
  distinct transport from the pre-extracted-tree staging route tracked in #73,
  which verifies every component against `firmwareInfo` + provenance before
  reboot. The SSHJ transport itself (connect/auth/SFTP/exec) is unit-tested and
  bundled in the APK; the full on-device flash (partial-upload behaviour,
  post-extraction component/provenance checks, and the #51 stall/cancellation
  semantics) still needs hardware evidence before this route is treated as
  release-verified. See #73 for the reconciliation.

### Fixed
- **Windows release build no longer fails on duplicate OSGi manifests.** SSHJ
  pulls in BouncyCastle, whose `bcpkix`/`bcutil`/`bcprov` jars each ship an
  OSGi manifest at the same path; the Android packaging now excludes the
  duplicates so the resource merge succeeds.

## [0.1.16] - 2026-09-04

### Fixed
- **Firmware picker dropped result on rotation** (issue #49). The picker
  callback reference lived on `FilePickerRegistry`, which was cleared
  in `MainActivity.onDestroy()`. After a configuration change, AndroidX
  re-delivered the activity result to the new activity's launcher but
  the callback reference was null, so the URI was dropped silently and
  the picker never produced a `Selected:` line. Extracted a
  process-scoped `PickerBridge` into `commonMain` (testable from
  `commonTest`), so the result survives both rotation and `onDestroy`.
  `MainActivity.onCreate` now drains the bridge in a
  `LaunchedEffect(viewModel)` and forwards the result via the new
  `AppViewModel.applyPickResult(...)` method. 13 new unit tests pin the
  state machine; full rotation flow is covered.
- **Firmware picker was silently cancellable.** The `pickFirmwareFile`
  handler did `if (path == null) return@pickFile` — no UI feedback.
  Now sets `statusMessage = "Picker cancelled"` so the user sees the
  cancel on the firmware pane. The `Back` button and the system
  picker's own cancel UI both surface this message.

### Changed
- **Release signing identity is now stable** (closes the
  `INSTALL_FAILED_UPDATE_INCOMPATIBLE` / "package is not valid"
  blocker for sideloaded test builds). Prior releases were signed with
  a per-machine debug keystore whose fingerprint was different on every
  developer's laptop, so any user who installed a build from one
  developer and then tried to install a build from another got a
  signature-mismatch error. v0.1.16+ is signed with a single
  deterministic keystore committed at
  `androidApp/keystore/release.keystore` (alias `openpolaris`,
  SHA-1 `86:FE:A8:CD:93:D9:31:49:BA:95:84:D2:F3:CE:1A:60:6A:E2:74:8F`,
  SHA-256
  `5c72c56e09c9c157fa689df037933eafcbc88e73357ccde6eb8b5a684033a9fd`).
  A new `release.yml` workflow builds the signed APK on every `v*.*.*`
  tag push and attaches it to the GitHub Release.

  **Install note — please read before updating:** the new signing
  identity is different from any prior build, so Android will refuse
  to update in place. **Uninstall any previous OpenPolaris build
  before installing v0.1.16.** After this one-time uninstall, future
  versions signed with the same committed key will install cleanly as
  updates.

### Added
- **`androidApp/key.properties.example`** — a committed template for
  `androidApp/key.properties` (gitignored), so anyone rebuilding locally
  knows what to fill in.

## [0.1.15] - 2026-09-04

### Fixed
- **VR mode (3D view) tap-to-exit did not work.** VRActivity declared
  the tap-to-exit `OnClickListener` on a `FrameLayout` that was a
  sibling of a full-screen `GLSurfaceView`. The `GLSurfaceView` child
  consumed the touch dispatch, so the `FrameLayout`'s listener never
  fired and the activity could not be dismissed by tapping. The
  activity comment even promised "tap anywhere on the VR view to exit"
  but the implementation did not deliver that. Move the click listener
  directly to the `GLSurfaceView` with `isClickable=true`; set the
  "tap to exit" overlay `TextView` to `isClickable=false` /
  `isFocusable=false` so it cannot intercept the tap. Verified
  end-to-end on emulator 1080x2340 in landscape: a single tap at
  screen centre returns the user to the launcher.

### Known limitations
- **Head-tracking on emulator.** `adb emu sensor set` exposes only
  `acceleration/gyroscope/magnetic-field/orientation` on this build.
  `TYPE_ROTATION_VECTOR` is fused in the framework but the fusion
  is not driven by the orientation console command, so the close-up
  view as the user moves their head cannot be exercised on
  emulator. The math (CardboardWarp, VrStereoShaders, RecenterMath)
  has unit-test coverage; the on-device experience must be
  confirmed on a real Cardboard-class viewer.

## [0.1.14] - 2026-09-04

### Fixed
- **Firmware file picker broken on Android** (the top user complaint
  after v0.1.13). The `OpenDocument` contract fires
  `Intent.ACTION_OPEN_DOCUMENT`, which the system `DocumentsUI`
  picker renders with single-tap = preview. Tapping a `.zip` file
  fired `ACTION_VIEW` (no app handles `application/zip` VIEW), got
  result code `-91` (`ActivityManager.START_CLASS_NOT_FOUND`), and
  the picker silently stayed open. The only way to actually pick
  a file was long-pressing it to reveal the "Select" action — a
  completely undiscoverable gesture. Switched to
  `ActivityResultContracts.GetContent()` (`ACTION_GET_CONTENT`),
  which uses single-tap = select on every supported Android
  version. The picker now closes immediately on tap, and the
  firmware pane shows `Selected: picked_<ts>_<name>.zip (<size> B)`
  as expected. The `Back` button cleanly cancels (preserves the
  previous selection, if any). No persistent URI permission is
  needed because `FilePickerRegistry.handleResult` already copies
  the picked bytes into `cacheDir` before returning an absolute
  filesystem path. Touched files: `MainActivity.kt` (launcher
  swap) and `FilePicker.kt` (contract signature change
  `Array<String>` → `String`).

## [0.1.13] - 2026-09-04

### Added
- **In-app User Manual** (closes the long-running "add a manual"
  ask). The `Guide` callout now opens `UserManualPane`, which loads
  the bundled `docs/USER-MANUAL.md` (`composeApp/src/commonMain/resources/USER-MANUAL.md`,
  21 KB) and renders it inside `CalloutDialog`'s single bounded
  `verticalScroll` (so the manual scrolls with the rest of the
  dialog body and the v0.1.11 no-same-axis-nested-scrollables
  contract still holds). Sections, paragraphs, bullet lists,
  fenced code blocks, and the one bundled screenshot
  (`screenshots/openpolaris-desktop-v1.0.0.png`) all render. The
  source of truth remains `docs/USER-MANUAL.md` on GitHub — the
  bundle is a copy so users can read the manual offline / on
  mount, without needing network access.
- **Bundled resources for the manual**: `USER-MANUAL.md` and
  `screenshots/openpolaris-desktop-v1.0.0.png` are now part of
  the APK under `assets/`, loaded via the existing
  `readResourceText` / `readResourceBytes` expect/actual. The
  Android actual uses `ctx.assets.open`; the JVM desktop actual
  uses `classLoader.getResourceAsStream` and decodes PNGs with
  `org.jetbrains.skia` (already on the JVM classpath via
  Compose for Desktop).
- **README link**: `README.md` now surfaces `docs/USER-MANUAL.md`
  in its Documentation table as the primary end-user manual,
  marked as bundled inside the app under the **Guide** callout.

### Tests
- `CalloutDialogNoScrollWrapperTest` extended with
  `userManualPaneIsNotAVerticalScroll` — pins that the new
  `UserManualPane.kt` does not introduce its own
  `Modifier.verticalScroll` and continues to defer to
  `CalloutDialog`'s scroll.
- `UserManualPaneBundledAssetTest` (new) reads
  `USER-MANUAL.md` via `readResourceText` and asserts the
  bundle is non-empty, the first heading is
  `# Open Polaris — User Manual`, and the referenced screenshot
  asset resolves via `readResourceBytes`.

## [0.1.12] - 2026-09-04

### Fixed
- **Several dialog forms still unreachable on landscape phones**
  (closes #47). v0.1.11 fixed the v0.1.10 Settings-dialog collapse
  but did not address three other panes where the dialog body was
  too narrow for the controls.
  - **Camera pane `StepperRow`**: the label was squeezed to ~0
    width when the two `OutlinedButton`s took their natural
    width first, so the integer value was invisible. Switched to
    a vertical `Column` with the label on top and the buttons
    side-by-side with `weight(1f)` below. Compact `contentPadding`
    (8/4 dp) keeps the row height modest.
  - **Slew / Goto `Lat`/`Lng` fields**: laid out side-by-side
    inside a 250dp dialog the `OutlinedTextField` label got
    rotated to vertical text. Stacked the two fields vertically
    with `fillMaxWidth()`.
  - **Helpers (Astro) pane**: all four rows (`Dither`, `Settling`,
    `Limits`, `Auto-level`) overflowed the 250dp-wide dialog by
    ~28dp, clipping controls and rotating the read-only caption
    to vertical text. Restructured each row into a two-line
    layout — read-only label and current value on the first
    line, interactive controls on the second.
- **`FeatureFlagsPane` weight regression** (closes #47
  firmwareUpload reachability). The `Modifier.weight(1f, fill = true)`
  v0.1.10 added to pin the build-identity footer created a
  circular measurement inside the AlertDialog's `text` slot and
  collapsed the dialog to 284px regardless of the outer
  `CalloutDialog` scroll, clipping all 25 flag rows. The
  version label is no longer pinned, but it now scrolls with the
  list so every flag (including `firmwareUpload`) is reachable.
  `CalloutDialogNoScrollWrapperTest.featureFlagsPaneOwnsZeroVerticalScrolls`
  is updated to drop the removed-weight assertion.
- **`PlatformFile.deleteIfExists` (Android) returned `true` for
  missing files**. The Android actual was
  `f.delete() || !f.exists()`. When the file does not exist
  `f.delete()` returns `false`, but `!f.exists()` returns `true`,
  so the whole expression returned `true`. The JVM actual
  (`Files.deleteIfExists(p)`) was already correct, so the bug
  was Android-only. User-visible effect: tapping
  **Forget saved mount** in the Reconnect dialog with no
  marker file present reported
  *Forgot saved mount* (success) instead of
  *No saved mount to forget*. Caught by
  `AppViewModelSessionMarkerTest.forgetMarkerWithoutFileIsANoOp`
  — note that `:composeApp:testDebugUnitTest` resolves
  `PlatformFile` `expect/actual` to the Android variant even
  though the test runs on the JVM host.

## [0.1.11] - 2026-09-04

### Fixed
- **Callout dialog body clipped on landscape phones** (closes #45
  follow-up, completes the v0.1.8 fix). The Slew callout's Plate
  solve section, Slew/Cancel buttons, and rotated Lat/Lng labels
  were clipped at 472 px below the visible 880x948 dialog area
  because v0.1.6's "no same-axis nested scrollables" policy
  (reverting v0.1.5's outer `verticalScroll`) only added a per-pane
  scroll to Settings. Every other callout (GotoPane, CameraPane,
  FirmwarePane, etc.) was re-clipped at the bottom of the
  AlertDialog's bounded `text` slot.
  - v0.1.10 added `Modifier.weight(1f, fill = true)` to the inner
    FeatureFlagsPane Column so its build-identity footer was
    pinned. That weight is exactly the bounded-height precondition
    the v0.1.5 outer scroller was missing.
  - v0.1.11 therefore relocates the single `verticalScroll` from
    `FeatureFlagsPane.kt` up into the outer `CalloutDialog`
    Column in `OpenPolarisApp.kt`, keeping the inner
    FeatureFlagsPane weight. The total `verticalScroll` count
    across the commonMain UI tree is still exactly 1
    (`CalloutDialogNoScrollWrapperTest.noSameAxisNestedVerticalScrollsAcrossUiTree`),
    and every callout now scrolls, including Slew which reveals
    its previously clipped Plate solve section, Slew/Cancel
    buttons, and rotated Lat/Lng labels.

### Tests
- `CalloutDialogNoScrollWrapperTest` inverted to enforce the new
  v0.1.11 policy:
  - `calloutDialogBodyOwnsExactlyOneVerticalScroll` asserts the
    `CalloutDialog` body in `OpenPolarisApp.kt` is the sole
    `Modifier.verticalScroll` owner and the `rememberScrollState`/
    `verticalScroll` imports are present.
  - `featureFlagsPaneOwnsZeroVerticalScrolls` asserts
    `FeatureFlagsPane.kt` has no `Modifier.verticalScroll` but
    still uses `Modifier.weight(1f, fill = true)` on its inner
    Column (footer pin).
  - `noSameAxisNestedVerticalScrollsAcrossUiTree` unchanged
    (asserts total across `OpenPolarisApp.kt` / `FeatureFlagsPane.kt` /
    `FullControlPanes.kt` / `Panes.kt` is still 1).
- `MobileResponsiveLayoutContractTest.calloutDialogBodyOwnsTheSoleVerticalScroll`
  inverted from its v0.1.9 name
  `calloutDialogBodyIsStillNotAVerticalScroll` to reflect the
  v0.1.11 ownership inversion.

## [0.1.9] - 2026-09-03

### Added
- **Compose UI test baseline** (resolves #47).
  `MobileResponsiveLayoutContractTest` adds 9 source-level policy-pin
  tests under `composeApp/src/commonTest/kotlin/dev/openpolaris/ui/`
  that lock down the v0.1.8 mobile responsive-layout contract. The
  tests run on every CI invocation via `./gradlew :composeApp:jvmTest`
  and require zero new dependencies.
  - `phoneDetectionUsesBothSizeClasses` pins that the phone
    detection combines width and height size classes (so landscape
    phones with Compact height get the phone layout, not the tablet
    layout).
  - `operateItemsPlusMoreItemsPartitionIsExclusiveAndTotal` pins that
    OperateItems (Connection, Slew, Camera, Preview) plus MoreItems
    (Helpers, Firmware, VR, Readme, Settings) are disjoint and total
    9 callouts.
  - `dangerousCalloutsAreBehindMoreMenu` pins that destructive or
    admin panes live in the overflow More menu, not the main rail.
  - `moreMenuButtonIsPresentInPhoneRail` pins the MoreMenuButton
    handle is wired into the phone rail.
  - `firmwarePaneIsPaginatedIntoThreeSteps` pins
    `FirmwareStep1`/`2`/`3` exist as `private fun`s and the
    `FirmwarePane` owns the step state.
  - `cameraPaneIsLaidOutInTwoColumns` pins CameraPane builds a
    stepper list and partitions it into two columns.
  - `connectionPaneUsesFlowRowNotRow` pins the connection pane opts
    into `ExperimentalLayoutApi` for FlowRow reflow.
  - `calloutDialogBodyIsStillNotAVerticalScroll` re-pins the v0.1.6
    #40 / #42 contract that the callout dialog body is a plain
    Column with no verticalScroll (regression guard).
  - `settingsPaneStillExposesBuildIdentity` re-pins the v0.1.5 #43
    fix that the settings pane exposes the `versionLabel` parameter
    for build identity.

## [0.1.8] - 2026-09-03

### Fixed
- **Callout dialog clipped on landscape phones** (resolves #45).
  Three tall panes (Firmware, Camera, Connection) used a single
  Column that overflowed the dialog on landscape phones whose
  height is only ~360 dp. Each pane has been redesigned:
  - `FirmwarePane` is now paginated into three sub-composables
    (Step 1: file picker + MD5, Step 2: delivery + SSH, Step 3:
    upload progress) with Back/Next buttons. Step 1's Next is gated
    on both a picked file and the feature flag.
  - `CameraPane` lays its 10 steppers out as a 2-column grid
    (`Row` with two `weight(1f)` Columns) so a 320 dp phone fits
    without clipping.
  - `ConnectionPane` swaps its primary button `Row` for a
    `FlowRow` (`@OptIn(ExperimentalLayoutApi::class)`) so the
    buttons reflow when the dialog is narrow.
- **Callout rail density** (resolves #46). The single 9-item
  horizontal rail overflowed on 320 dp landscape phones. The
  callouts are now partitioned: 4 always-visible **Operate**
  items (Connection, Slew, Camera, Preview) plus a **More** menu
  button (handle icon) that opens a dropdown of the remaining 5
  admin items (Helpers, Firmware, VR, Readme, Settings). On
  tablets / Expanded width the rail stays vertical with all 9
  callouts visible.

### Changed
- Phone detection now uses **both** width and height size classes:
  `wide = !widthCompact && !heightCompact`. Previously a phone in
  landscape (width Expanded, height Compact) was being routed to
  the tablet layout, which only made the callout-clipping problem
  worse.
- Status strip and Az/Alt readout now use `MaterialTheme.typography`
  styles (`titleSmall`, `bodySmall`) instead of unstyled `Text`.
  This is a prerequisite for a future dark-mode contrast pass.
- A `NightTypography` override on `Theme.kt` lets the readouts
  pick up a system font consistently across light and dark.

## [0.1.7] - 2026-09-03

### Fixed
- **Critical: first-launch crash on Android 14** (resolves #43).
  The runtime permission launcher was registered inside
  `setContent { remember { ... } }`, which fires during the first
  composition frame — *after* the activity reaches RESUMED. Android's
  `ActivityResultRegistry.register` enforces "must be called before
  STARTED" and throws `IllegalStateException` on Android 14 (API 34).
  Result: the published v0.1.6 APK crashed instantly on launch with
  no UI. Fix hoists `permissionLauncher` to a member field (matching
  the working `openDocumentLauncher` pattern) and uses a
  `pendingPermissionResult` trampoline to hand the grant back into
  the composable. Verified on an Android 14 x86_64 emulator:
  install → tap launcher icon → MainActivity is topResumedActivity,
  no `FATAL EXCEPTION` in logcat, app renders the "Find & wake
  Polaris…" UI. Closes the regression first reported in #43.

## [0.1.6] - 2026-09-03

## [0.1.6] - 2026-09-03

### Fixed
- **Reverted `verticalScroll` wrapper on `CalloutDialog`** (regression
  in v0.1.5). The wrapper was added as a "best of breed" UI/UX polish
  fix, but it directly undid the `ff0672a` fix for #40 ("android app
  crashes on open") and made the app fail to start on Android. The
  dialog body is now a plain `Column` again — matching the Benro
  Connect aesthetic, restoring the #40 fix, and avoiding a visible
  scroll bar in a 320×568 dp landscape phone. Tall panes (Firmware,
  Camera) are redesigned to fit on screen rather than relying on a
  scroll bar; Settings uses collapsible sections (Day-to-day /
  Advanced / Admin).

## [0.1.5] - 2026-09-03

### Added
- **Collapsible Settings sections** (`FeatureFlagsPane`).
  The 25 runtime feature flags are now grouped into three collapsible
  sections in the Settings dialog:
  - **Day-to-day** (expanded by default) — safe flags the user can flip
    with a plain toggle.
  - **Advanced** (expanded by default) — read-only knobs whose wire
    path is not yet verified, surfaced for visibility.
  - **Admin** (collapsed by default, header rendered in the error
    colour) — destructive actions (reboot, shutdown, firmware upload,
    SD format). Every change still requires an explicit confirm
    dialog, but the section starts collapsed so a casual user is not
  one tap away from the dangerous toggles.
  - The section policy is a pure function (`sectionFor`) and is
    pinned by `FeatureFlagsSectionPolicyTest` so a future edit of
    the `safe` / `destructive` flags cannot silently move a
    destructive flag out of the Admin section.
- **UI/UX review document** (`docs/UI-UX-REVIEW-2026-09.md`).
  Comprehensive audit of the OpenPolaris surface (6,830 LoC across 14
  files) covering layout, discoverability, admin vs. day-to-day
  separation, consistency, dead code, per-pane notes, and the fixes
  landed in this release.

### Changed
- **Callout rail labels** (`OpenPolarisApp.kt`). Replaced cryptic
  glyphs (`Cam`, `FW`, `VR`, `?`, `Cfg`) with full words
  (`Camera`, `Firmware`, `3D view`, `Guide`, `Settings`) so a
  first-time user can read the rail without hovering for tooltips.
  Longest label is 8 characters; fits the 320 dp-wide compact rail
  without overflow.
- **Callout dialogs deliberately do NOT scroll** (`CalloutDialog`).
  Content is laid out top-to-bottom in a plain `Column`; if a pane
  is taller than the dialog, Material's default `AlertDialog`
  clips it. This mirrors the Benro Connect app (no scroll bars on
  detail panes) and was specifically required by the locked 320×568
  dp landscape orientation for the Android app. Tall panes are
  redesigned to fit on screen (Settings now uses collapsible
  sections) rather than wrapping in a scroll bar. An earlier
  `verticalScroll` wrapper was added in this release and then
  reverted before tagging because it directly undid the
  `ff0672a` fix for #40 ("android app crashes on open").

### Removed
- **Dead code: `StatusPane`** (`Panes.kt`). The function was defined
  but had zero callers (verified by `grep`). The same status info
  (mode / battery / tracking / half-speed / AHRS) is already always
  visible via the `StatusStrip` and `PositionReadout` chrome in
  `OpenPolarisApp`.

## [0.1.4] - 2026-09-03

### Added
- **Windows desktop installer pipeline** (`:desktopApp:createDistributable`,
  `:desktopApp:packageMsi`, `:desktopApp:createExeInstaller`).
  - App-image folder (bundled JRE + `OpenPolaris.exe`) via jpackage.
  - MSI installer via jpackage `--type msi` + WiX 3.0+
    (`choco install wixtoolset` on the build host).
  - Single-file EXE installer via Inno Setup 6+ (`:desktopApp:createExeInstaller`,
    skipped on non-Windows hosts).
  - Skiko AWT native runtime resolved per host OS via
    `compose.desktop.currentOs`, so a Windows build pulls windows-x64
    natives automatically.
- **Windows CI job** (`.github/workflows/ci.yml::windows-desktop`):
  builds app-image, MSI, and Inno EXE on `windows-latest`. Explicit
  WiX install + `candle -?` preflight + non-empty-MSI verification
  so the job fails fast with a diagnostic instead of uploading a
  0-byte artifact (#41). App-image build is independent of the MSI
  step so a broken WiX install does not mask a working app-image.
- **v1 parity audit** (`docs/OPENPOLARIS-PARITY-2026-09-03.md`,
  467 lines). Compares OpenPolaris against the Benro Connect v1
  Polaris surface across all 9 protocol areas. Verdict: feature
  equivalent on every Benro Connect v1 Polaris capability; exceeds
  Benro in 12 areas (plate solving, BT-wake+AP-scan bridge, fail-closed
  MD5 gate, on-board install watcher, unsafe-override confirmation,
  feature flags pane, protocol trace viewer, embedded catalog, etc.).
  Scoped to Polaris ONLY — Theta is explicitly out of scope (Ricoh's
  360° camera product uses a different protocol and is not a Polaris
  feature). Verdict block lists T1–T6 excluded capabilities.

### Fixed
- **Firmware upload verify-before-upload is now fail-closed (#39).**
  In v0.1.3 the MD5 cross-check was opt-in: a blank or null
  `expectedMd5` was silently treated as "no cross-check" and the
  upload proceeded. v0.1.4 makes the MD5 **required** in the normal
  path so that an unverified bytes blob can never reach the SD card
  or the SCP/SSH transport.
  - `FirmwareUpdateController.start()` now takes a new
    `unsafeAllowNoChecksum: Boolean = false` escape hatch. The
    `expectedMd5` parameter remains `String? = null` for source
    compatibility, but is now treated as **required** in the normal
    path: a blank or null value causes `start()` to return
    `Status.Failed("missing expected MD5; ...")`. Production callers
    in `AppViewModel.uploadFirmware()` always supply a real value and
    never set `unsafeAllowNoChecksum = true`. The MD5 gate runs
    **before** the SD free-space pre-flight and **before** any
    delivery dispatch, in this exact order:
    1. empty bytes
    2. 128 MB size cap
    3. MD5 presence (blank/null → `Failed`, unless
       `unsafeAllowNoChecksum = true`)
    4. MD5 format (must be exactly 32 hex characters)
    5. MD5 compare (case-insensitive)
    6. SD free-space pre-flight (§6 #4)
    7. delivery dispatch
  - `AppViewModel.uploadFirmware()` pre-validates the user-pasted
    expected MD5 (trim, length, hex charset) and short-circuits to
    `Status.Failed(...)` with a clear message on bad input. The
    production path never sets `unsafeAllowNoChecksum = true`.
  - 4 new controller tests cover the fail-closed behaviour
    (`blankExpectedMd5FailsBeforeAnyWireTraffic`,
    `nullExpectedMd5FailsBeforeAnyWireTraffic`,
    `malformedExpectedMd5FailsBeforeAnyWireTraffic` — 5 bad cases —
    and `unsafeAllowNoChecksumTrueSkipsMd5Check` which replaces the
    prior `md5NullBehavesAsBefore` opt-in test). 16 pre-existing
    happy-path / error-path tests were updated to pass a real
    `expectedMd5 = md5Of(payload)` (or `unsafeAllowNoChecksum = true`
    for the single test that exercises the NoOp-delivery sentinel
    and is unrelated to MD5). All
    `:shared:jvmTest` and `:composeApp:jvmTest` pass.
  - `docs/FIRMWARE-UPLOAD-AUDIT-2026-09-01.md` §6 #2 progress note
    updated to reflect the v0.1.4 order and the v0.1.x "free-space
    runs first" wording is now marked stale.
- **Android ANR on open + landscape lock (#40).** The
  `MountWifiScan` BroadcastReceiver was being parked on the main
  thread by a `runBlocking` call, producing a ~5 s ANR. Now uses
  `suspendCancellableCoroutine` + `withTimeoutOrNull` on
  `Dispatchers.IO` with a single `@Volatile` continuation slot that
  bridges the main-thread broadcast to the IO-parked coroutine.
  `MainActivity` is now `screenOrientation="sensorLandscape"`,
  `configChanges="orientation|screenSize|screenLayout|smallestScreenSize"`,
  and `resizeableActivity="true"`. Also: 'Open Polaris' header
  removed from `StatusStrip`; `CalloutDialog` no longer wraps content
  in `verticalScroll`.
- **Desktop Wake + Bridge buttons now wired (#41-related).**
  Previously clicking Wake or Bridge in the Connection pane did
  nothing (the buttons existed but had no viewmodel handlers).
  Wired through `AppViewModel` so the desktop mirrors the Android
  flow: BT-wake on the gimbal MAC if reachable, then AP-scan for
  `polaris_*` networks, then connect.
- `ResponseParser`: the live-captured wire body shape
  `1&<code>&<type>&<payload>#` is now accepted. Previously the
  parser required the body to start with `&<code>...` which silently
  rejected every legitimate gimbal frame. All 5 protocol tests that
  parse such frames are now green.
- `BurstKt` (`:liveBurst` task) — fixed the gradle wiring so
  `tools:cli-probe:liveBurst` actually invokes the 9-code burst
  instead of running the default smoke probe.
- `FileList::fromFrame` method-reference was inapplicable to the
  `FileListRequest` request-type parameter of the FILE_LIST
  descriptor; replaced with an explicit lambda in `CommandTable`.
  The VM supplies the response-side parser separately so behaviour
  is unchanged.
- `CommandTableTest.burstPreCameraParsersCoverAllSteps` now exercises
  the actual parsers for all 9 burst codes (808, 809, 802, 778, 779,
  775, 824, 524, 543) instead of silently skipping 5 of 9 via a
  `?: continue` fallback. A new burst code in `CommandTable` will
  fail the test rather than pass with reduced coverage.
- Polkit: `/etc/polkit-1/rules.d/50-openpolaris-wifi-scan.rules`
  installed and active. Silences the GNOME WiFi-panel auth flood
  by short-circuiting the 8 relevant NetworkManager actions to
  `polkit.Result.YES` for user `ian`. Deployed via
  `scripts/install-wifi-polkit-rule.sh` (idempotent, uses `pkexec`
  with a graphical agent).

### Notes
- No protocol changes. The only signature change on
  `FirmwareUpdateController.start()` is the new
  `unsafeAllowNoChecksum: Boolean = false` parameter (defaulted, so
  it is source- and binary-compatible at the call site). Callers
  wishing to preserve the v0.1.x "MD5 is optional" behaviour must
  explicitly pass `unsafeAllowNoChecksum = true`.
- Android `versionName = "0.1.4"`, `versionCode = 5`.
- Windows MSI build requires WiX 3.0+ on the build host. The
  Compose plugin does NOT auto-download WiX; install with
  `choco install wixtoolset` before running `:desktopApp:packageMsi`.

## [0.1.3] - 2026-09-02

### Fixed
- **Firmware upload verify-before-upload (Phase 1a §6 #2 of the
  firmware audit):** every byte of the chosen local zip is now hashed
  with a pure-Kotlin RFC 1321 MD5 and compared (case-insensitive,
  trim-tolerant) to a user-pasted expected MD5 before any wire/SCP
  traffic. The 121 MB SD free-space pre-flight still runs first. A
  mismatch short-circuits with `Status.Failed("MD5 mismatch: ...")`
  and no firmware-related opcodes are written to the socket — mirrors
  the `crcInfo` MD5 step the production `polestar_app` performs
  during the on-device install. Wired end-to-end:
  - `shared/.../util/Md5.kt` (new) — 14 unit tests, all green.
  - `shared/.../domain/FirmwareUpdateController.kt` — new
    `expectedMd5: String?` parameter + cross-check + 3 new
    controller tests covering match, mismatch-no-wire, and null
    backwards-compatible behaviour.
  - `composeApp/.../ui/AppViewModel.kt` — `firmwareExpectedMd5` user
    input state, `pickedFirmwareMd5` computed surface, and
    `Md5.digest(bytes)` computation at upload time (avoids reading
    the 50 MB zip twice).
  - `composeApp/.../ui/Panes.kt` `FirmwarePane` — `OutlinedTextField`
    for the expected hash and a "Local MD5: …" display line.
  - `docs/FIRMWARE-UPLOAD-AUDIT-2026-09-01.md` — append-only
    progress log for §6 #2.
  - All 476 `:shared:jvmTest` tests pass.

### Notes
- 128 MB size cap and SD free-space pre-flight (Phase 1a §6 #3, #4)
  were already in place in v0.1.2 and remain unchanged.
- v0.1.3 is a bug-fix release. No protocol changes, no API-breaking
  changes for downstream Kotlin/Compose consumers of `shared`.

## [Initial] - 2026-08-27

### Added
- **Relocated** the OpenPolaris Kotlin/Compose client from
  `agents/benro-polaris-firmware-analysis` of
  [benro-polaris-firmware-patcher](https://github.com/ian-morgan99/benro-polaris-firmware-patcher)
  to its own home at
  [OpenPolaris](https://github.com/ian-morgan99/OpenPolaris).
- **Re-rooted** the source tree: `polaris-client/*` is now the
  repository root.
- **History rewritten** with `git filter-branch --subdirectory-filter
  polaris-client` to keep only the client commits.  All firmware-patcher
  infrastructure commits removed.
- `LICENSE` (MIT).
- `NOTICE` recording the origin.
- `docs/FIRMWARE-ANALYSIS-ALPACA.md` (495 lines of firmware ground-truth
  context that informs the protocol implementation).

### Notes
- The `polaris-client/docs/` subdirectory remains the canonical project
  documentation (SPEC, PROTOCOL, ARCHITECTURE, PLAN, OVERVIEW,
  SMOKE-TEST, EVALUATION).
- For the firmware-patcher side of the Polaris ecosystem (HDMI geometry,
  Pentax libgphoto2 integration, FwPkt rebuild), see
  [benro-polaris-firmware-patcher](https://github.com/ian-morgan99/benro-polaris-firmware-patcher).

## 0.1.10

Pinned the build-identity footer in the Settings dialog so it is always
visible (not clipped by the AlertDialog's bounded `text` slot). The
inner scrollable Column now uses `Modifier.weight(1f)` so the version
label is always pinned to the bottom of the dialog instead of being
rendered off-screen on portrait and landscape phones.

This was the reason release APKs were being misread as "0.1.6" — the
in-app label was being clipped below the dialog viewport, so users
couldn't visually confirm which build they were running. With this
fix, `v0.1.10 (dev.openpolaris.app)` is now always visible in the
Settings dialog footer.

v0.1.10 test baseline: 70 tests pass (`./gradlew :composeApp:jvmTest`).
The `settingsPaneStillExposesBuildIdentity` test was strengthened to
pin the `Modifier.weight(1f)` requirement so a future edit cannot
silently regress to the clipped-footer layout.
