# Building OpenPolaris

This document captures the toolchain setup required to build OpenPolaris
desktop and Android targets.

## Toolchain

| Tool         | Version         | Location                                |
|--------------|-----------------|-----------------------------------------|
| JDK          | Temurin 21      | `/home/ian/jdk/jdk-21.0.5+11`           |
| Android SDK  | API 34/35/36    | `/home/ian/android-sdk`                 |
| Kotlin       | 2.0.21          | resolved by Gradle from Maven Central   |
| AGP          | 8.7.2           | resolved by Gradle from Maven Central   |
| Gradle       | 8.10.2          | via `./gradlew` wrapper                 |

The host **does not** have a JDK 17 toolchain. The Android build is
configured to compile to Java 17 bytecode using a JDK 21 toolchain.
See `gradle.properties` (`org.gradle.java.home` +
`org.gradle.java.installations.paths`) and `shared/build.gradle.kts`
(removed `kotlin.jvmToolchain(17)`, kept `compileOptions VERSION_17` +
`jvmTarget = "17"`).

### Why Gradle is pinned to 8.10.2 (do not bump to 9.x yet)

A working-tree edit bumped the wrapper to Gradle 9.7.1 on 2026-11-18 and was
never committed. It was tested on 2026-11-27 and **fails immediately**:

```
$ ./gradlew help --no-daemon          # distributionUrl = gradle-9.7.1-bin.zip
* Where:  composeApp/build.gradle.kts line: 17
* What went wrong:
org/gradle/api/internal/plugins/DefaultArtifactPublicationSet
> org.gradle.api.internal.plugins.DefaultArtifactPublicationSet
BUILD FAILED in 5s
```

AGP 8.7.2 references a Gradle **internal** class that Gradle 9 removed, so the
failure is a `NoClassDefFoundError` at plugin application time — it is not a
deprecation and cannot be suppressed. With the committed 8.10.2 the same command
is `BUILD SUCCESSFUL in 6s`.

CI runs `./gradlew` (`.github/workflows/ci.yml`), so the wrapper version is what
CI actually builds with; committing 9.7.1 would break every workflow, not just
local builds. A Gradle 9 move needs AGP 9.x first, and should be done as its own
change with a full `:shared:jvmTest :composeApp:jvmTest` run rather than as a
wrapper edit.

Note that the "Gradle 9 deprecation notices" recorded in
`docs/BUILD-EVIDENCE-2026-11-10.md` are warnings emitted *by* Gradle 8.10.2
about features that will break in Gradle 10 — they are not evidence that Gradle 9
was ever used or tested.

## Environment

Set `ANDROID_HOME` (or `ANDROID_SDK_ROOT`) before running Gradle:

```bash
export ANDROID_HOME=/home/ian/android-sdk
export ANDROID_SDK_ROOT=/home/ian/android-sdk
```

## Targets

```bash
# Desktop JVM (runs the local PolarisSim stub server / app)
./gradlew :desktopApp:run

# All JVM unit tests (shared + composeApp)
./gradlew :shared:jvmTest :composeApp:jvmTest

# Android debug APK
./gradlew :androidApp:assembleDebug
# Output: androidApp/build/outputs/apk/debug/androidApp-debug.apk (~9.6 MB)

# Full build (all targets)
./gradlew build
```

## Windows desktop executable

The `:desktopApp` module applies the Compose Desktop application plugin, so it
can produce a self-contained Windows distribution (bundled JRE +
`OpenPolaris.exe`) via jpackage. Run these **on** a Windows machine with JDK 17
or 21 installed — no VS Code required:

```bat
:: Self-contained folder at desktopApp\build\compose\distributions\OpenPolaris\
gradlew.bat :desktopApp:createDistributable

:: MSI installer at desktopApp\build\compose\packages\ (requires WiX 3+,
:: e.g. `choco install wixtoolset` — jpackage does NOT auto-download WiX)
gradlew.bat :desktopApp:packageMsi

:: Single-file EXE installer via Inno Setup (Windows hosts only; skipped elsewhere)
gradlew.bat :desktopApp:createExeInstaller
```

`createDistributable` only needs a JDK (no Windows-specific tooling); it
produces the app-image folder that the other two installers wrap.

`packageMsi` invokes jpackage with `--type msi`, which in turn shells out
to WiX's `candle`/`light` to compile the MSI. The Compose plugin does
**not** auto-download WiX — you must install it yourself. On a
Windows build host: `choco install wixtoolset` (or grab the binary
distribution from <https://wixtoolset.org/releases/> and add it to PATH).

`createExeInstaller` wraps the app-image folder in an Inno Setup script
(generated at `build/inno/OpenPolaris.iss`) and compiles it with ISCC,
producing `OpenPolaris-Setup-1.0.0.exe` under
`desktopApp\build\inno\output\`. It needs [Inno Setup 6+](https://jrsoftware.org/isinfo.php)
on the host — either on PATH (e.g. `choco install innosetup`), in a standard
install location, or pointed at via the `INNO_SETUP_HOME` env var. On non-Windows
hosts the task runs its dependencies and then skips, so it is safe to invoke
anywhere; use `:desktopApp:generateInnoScript` alone if you just want to inspect
the generated `.iss`.

The Skiko AWT runtime resolves per host OS (`compose.desktop.currentOs` in
[`desktopApp/build.gradle.kts`](../desktopApp/build.gradle.kts)), so the Windows
build pulls the windows-x64 native libraries automatically. Alternatively,
trigger the **CI** workflow from the Actions tab: the `windows-desktop` job
runs on `windows-latest`, builds all three artifacts (app-image zip, MSI, and
Inno Setup EXE installer), and uploads them for download.

## Why Temurin 21 instead of 17

AGP 8.7.2 will happily consume JDK 21 to compile to Java 17 bytecode.
The previous `kotlin.jvmToolchain(17)` block forced Gradle to look
specifically for a JDK 17 install. With no JDK 17 on the host, the
build aborted with `Cannot find JDK 17 toolchain`.

Removing the explicit toolchain pin and using `compileOptions` +
`jvmTarget` for the source/target level is the supported idiom for
"compile to Java N with whatever JDK the daemon is using".
