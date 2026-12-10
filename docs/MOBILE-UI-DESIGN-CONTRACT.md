# Mobile UI design contract

The rules every OpenPolaris screen must satisfy on phone sizes.
Enforced by source-contract tests (`MobileResponsiveLayoutContractTest`,
`CalloutDialogNoScrollWrapperTest`, `MobileCompactControlsContractTest`,
`MobileCompactDensityContractTest`, `UiAccessibilityContractTest`) so a
regression fails CI instead of reaching a device (issue #47).

## Breakpoints

- Phone detection uses **both** `WindowWidthSizeClass` and
  `WindowHeightSizeClass`: a landscape phone (wide but short) is compact.
- Compact layouts are summary-first: primary actions visible, detail
  behind a graphic-backed Details disclosure. Desktop/tablet keep the
  expanded labelled surfaces.
- Primary destinations: Mission, Control, Camera, Astro, Gallery.
  Advanced surfaces live in overflow callouts.

## Scrolling

- Exactly **one** `verticalScroll` owner per callout: the
  `CalloutDialog` shell in `OpenPolarisApp.kt`. Panes never add their
  own scroll (nested scroll crashes measurement; zero scroll clips
  controls in landscape — issues #40/#42/#45).
- No `Modifier.weight(1f, fill = true)` inside a dialog `text` slot
  (circular measurement collapses the dialog).

## Touch and accessibility

- Compact graphic actions keep full accessibility names
  (`contentDescription`) even when the visual is icon-only.
- Minimum touch targets are preserved via the semantic surface even
  when the painted graphic is smaller (compact density pass).
- Critical warnings (destructive firmware, capture-unknown) stay
  visible in compact mode; only explanatory prose collapses.

## Dangerous actions

- Destructive flows (firmware upload, reboot, SD format, delete-all)
  keep explicit confirmation copy on every layout; compact mode may
  shorten labels but never removes the warning or the gate.
- Protocol-level destructive codes (789) are blocked in
  `MountSession` regardless of UI state (issue #64).

## Fields

- `OutlinedTextField` labels must never sit in a column too narrow for
  the label (the label rotates 90° instead of truncating). Stack
  label above field in narrow rows (compose-kmp-pitfalls §3).

## Verification

- `./gradlew :composeApp:jvmTest` runs the contract suite in CI.
- Screenshot/golden testing is not yet in place; the source-contract
  tests are the current gate. Adding Paparazzi/Roborazzi is tracked
  under #47 as follow-up infrastructure.
