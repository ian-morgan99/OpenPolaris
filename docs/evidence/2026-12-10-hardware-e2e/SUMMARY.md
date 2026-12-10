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

First-attempt Clog chain: `initiate-return ptp=0x200c` (DeviceBusy) →
gp=-8 → Stage-2 remap → `-115` logged as "storefull". SD has 249 GB
free, so "no space" is false. Ruled out: preview contention (292
state:0 confirmed), settle time (20 s waits), camera presence.

Filed: patcher#409 (DeviceBusy mislabelled as storefull + busy capture
path). The underlying DeviceBusy on an idle preview-off camera is the
primary defect; the mis-map is secondary.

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

- Capture success (blocked by DeviceBusy defect above)
- Settings writes beyond ISO (WB/EV/aperture/shutter use same path)
- K-3 III anything (not attached this session)
