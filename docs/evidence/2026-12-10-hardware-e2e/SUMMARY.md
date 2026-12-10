# Hardware E2E session — 2026-12-10

Rig: Polaris `polaris_d13e86` (FwVer 6.0.0.54.129, date 2026.12.09),
Pentax K-1 II attached (`286 state:1, photoFormat:1`), SD 249 GB free.
Identity verified three ways (AP association, route via wlp8s0, SSH FwVer).

## What works

- Read-only protocol: 284, 517, 265/266/267/268/275, 770, 775, 778, 802,
  286, 292, 543, 547, 539, 541 all reply correctly.
- ISO SET 258 subtype 1: `258@iso:3;ret:0;`, readback V:3 (800).
  Restore to V:0 confirmed after ~25 s (writes apply asynchronously;
  immediate readback can lag — consistent with IT2 descriptor lag).
- Preview stream delivers valid JPEGs (but see performance below).

## Capture: FAILS deterministically (firmware defect)

Verified frame `1&264&4&state:1;bulb:0;c:-1;#`:

1. Reply `264@state:1` (accepted, path SP_0033.jpg assigned in Mlog)
2. ~3 s later unsolicited `264@state:-115` (terminal failure)
3. No 773 file event, no file written (770 stays normal:22)

First-attempt Clog chain: `initiate-return ptp=0x200c` → gp=-8 →
Stage-2 remap → `-115` logged as "storefull".

**Correction (operator-confirmed):** `0x200c` IS StoreFull in this
codebase (`ptp.h:1241`; DeviceBusy is `0x2019`) — the Stage-2 naming
was right. And the 249 GB free figure is the **Polaris** SD
(`/app/sd`, code 775), a different card from the **Pentax** card in
the camera. The body returning StoreFull means the Pentax card is
full. Ruled out: preview contention (292 state:0 confirmed), settle
time (20 s waits), camera presence.

Delete path verified E2E: `772 SP_DEL_FILE type:1;path:<p>;` deleted
5 Polaris-side copies (`ret:0`, count 22→17) — but 772 targets
gimbal-side `/app/sd` files only (Benro Connect: "delete single
gimbal file"); it cannot free Pentax-card space. Capture still fails
afterwards, as expected. Freeing the Pentax card (in-camera
delete/format or card swap) is the unblock.

Filed: patcher#409 (corrected diagnosis: Pentax card full).

## Preview performance: ~0.1 fps (known defect)

20 s stream: 50,638 bytes, 2 JPEG frames. Matches patcher#374
(MJPG-Streamer ~0.08 FPS). Not re-filed; cross-referenced here.

## Code 282 instability (known, patcher#408)

Consecutive reads flip `format:0 → 3 → 0` (4th session re-confirmation).

## Tooling fix landed with this session

cli-probe `send` gained `--subtype N` (default 2). It previously
hardcoded subtype 2, making the verified subtype-4 capture frame
unsendable — which produced a misleading `state:-1005` on first try.

## Not proven

- Capture success (blocked by full Pentax card — operator action: free/swap card, then retry)
- Settings writes beyond ISO (WB/EV/aperture/shutter use same path)
- K-3 III anything (not attached this session)
