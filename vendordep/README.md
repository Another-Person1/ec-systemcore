# EtherCAT-IgH WPILib vendordep

A WPILib **vendordep** that lets FRC teams talk to EtherCAT devices from robot Java code on the **Systemcore**
controller, using the [IgH EtherCAT master](https://etherlab.org/en/ethercat/) (`libethercat`, `ecrt_*` API).

This vendordep is the **Java layer**. It has a hard runtime dependency on the **`ethercat-igh` .ipk** (built from
`systemcore/` in this repository), which must be installed on the Systemcore. That package ships the `ec_master`
and `ec_generic` kernel modules, the `ethercat` CLI, and `/usr/lib/libethercat.so.1` with its headers. Without the
.ipk installed (and the EtherCAT service running with a configured network interface in `/etc/ethercat.conf`),
every call into this library throws an `EtherCATException` telling you exactly that.

The `ethercat-igh` .ipk ports and packages the IgH/EtherLab EtherCAT Master to Systemcore OS; its master daemon and
kernel modules implement the EtherCAT main-device logic (the controller that drives the bus). This vendordep is the
thin Java layer on top: it gives FRC teams a simple interface to EtherCAT sub devices (sensors and other
non-actuator devices) without needing any industrial-Ethernet knowledge.

Naming note: "main device" / "sub device" are this library's own terms (the modern ETG EtherCAT terminology). The
upstream C API in `ecrt.h` still uses `ecrt_*master*`/`*slave*`, and the Javadoc keeps those names where it
references the C functions, so the IgH docs still map 1:1.

> **Competition use:** this library is for generic EtherCAT process-data I/O with sensors and non-actuator devices
> only. It is **not** for controlling actuators, and any use on a competition robot is subject to the current FRC
> Game Manual. The library deliberately has no heartbeat and no tie-in to FRC enable/disable, brownout, or comms
> loss.

## How it works (runtime dlopen, not link-time)

The JNI native library (`libEtherCATDriver.so`) is **not** linked against libethercat at build time. When it loads
(in `JNI_OnLoad`, once) it calls

```c
dlopen("libethercat.so.1", RTLD_NOW | RTLD_GLOBAL)
```

and resolves each needed `ecrt_*` symbol with `dlsym()` into a function-pointer table
(`src/main/driver/cpp/EtherCATJNI.cpp`). So the vendordep binds to whatever libethercat the .ipk actually
installed. If `dlopen` fails — .ipk not installed, or a desktop/simulation platform — every JNI entry point throws
`io.github.anotherperson1.ethercat.EtherCATException` with a clear message ("libethercat.so.1 not found — install
the ethercat-igh .ipk on the Systemcore"); the JVM is never crashed. On Windows/macOS the same source compiles as
a stub that always throws, so simulation projects still resolve the artifacts.

The bound API surface is the realtime core of `ecrt.h`: request/release the main device, domains, sub device
configs, PDO assign/mapping/registration, activate/deactivate, cyclic send/receive, send interval, and the three
`*_state` queries. Opaque C handles cross JNI as Java `long` (`0` = null/failure).

## Layout

| Path | Purpose |
|---|---|
| `src/main/java/io/github/anotherperson1/ethercat/` | High-level Java API (`EtherCATMainDevice`, `EtherCATDomain`, `SubDeviceConfig`, enums, state records) |
| `src/main/java/.../ethercat/jni/EtherCATJNI.java` | JNI class; `System.loadLibrary("EtherCATDriver")` in a static initializer |
| `src/main/driver/cpp/EtherCATJNI.cpp` | JNI implementation + dlopen/dlsym table over `libethercat.so.1` |
| `src/main/driver/include/ecrt.h` | Verbatim copy of the upstream IgH public header (the C API being bound) |
| `src/main/driver/symbols.txt` | Exported symbols of the JNI library (`JNI_OnLoad`, `JNI_OnUnload`, all `Java_...` entry points) |
| `EtherCAT-IgH.json` | Vendordep JSON template (expanded by the `vendordepJson` gradle task) |
| `build.gradle`, `config.gradle`, `publish.gradle`, `settings.gradle` | Build, based on the WPILib `vendor-template` (branch `2027`) |

Maven artifacts (groupId `io.github.another-person1`, base artifactId `ethercat-igh`):

- `ethercat-igh-java` — the Java library (jar + sources + javadoc)
- `ethercat-igh-driver` — the JNI `.so` per platform (`isJar: false`)
- `ethercat-igh-vendordep` — the vendordep JSON zip

## Building

```sh
cd vendordep
./gradlew build            # artifacts under build/ (outputs/, allOutputs/, repos/)
./gradlew build -PreleaseMode   # against the latest tagged WPILib release instead of development builds
./gradlew publishToMavenLocal   # or publish into build/repos/releases (a ready-made Maven repo layout)
```

Java 25 toolchain, as required by WPILib 2027. To build only the Systemcore target, configure the single-platform
block at the top of `config.gradle` or pass `-Ponlylinuxsystemcore`.

## Hosting / installing online

`EtherCAT-IgH.json` currently contains **placeholder** URLs:

- `mavenUrls`: `https://another-person1.github.io/ec-systemcore/maven/`
- `jsonUrl`: `https://another-person1.github.io/ec-systemcore/EtherCAT-IgH.json`

For teams to be able to use VS Code's *WPILib: Install vendordep from online* with this URL, you must replace them
with real locations: publish the Maven repository produced by `./gradlew publish` (the `build/repos/releases` tree,
or `build/allOutputs` rearranged as a Maven repo) e.g. on GitHub Pages or GitHub Releases, and host the expanded
`EtherCAT-IgH.json` next to it. `./gradlew publish` fills `build/repos/releases`; copy that tree to your hosting
location together with the expanded JSON from `build/repos/EtherCAT-IgH.json`.

The `wpilibYear` field pins the WPILib season this vendordep is built for (`2027_alpha7` here): 2027 WPILib
vendordep JSONs use `wpilibYear` — `frcYear` is the <=2026 key and can be rejected as an unexpected year key by
`vendor-json-repo`'s `check.py`. Because the value pins the accepted GradleRIO season, it must be re-released with
each WPILib release. Bump `pubVersion` in `publish.gradle` for each release of this vendordep.

The JNI dependency lists `windowsx86-64`, `linuxx86-64`, `osxuniversal`, `linuxarm64` and `linuxsystemcore` as valid
platforms with `skipInvalidPlatforms: true`: the desktop builds are throwing stubs (so simulation projects resolve
the artifacts), while real EtherCAT I/O only happens on `linuxsystemcore` (the Systemcore, aarch64) or
`linuxarm64`.

## Usage from robot code

```java
import io.github.anotherperson1.ethercat.*;
import java.nio.ByteBuffer;
import org.wpilib.framework.TimedRobot;

public class Robot extends TimedRobot {
  private EtherCATMainDevice mainDevice;
  private EtherCATDomain domain;
  private int offInValue;   // byte offset of an input PDO entry in the domain

  public Robot() {                                 // WPILib 2027 removed robotInit(); set up in the constructor
    mainDevice = EtherCATMainDevice.requestMainDevice(0);   // main device 0, per /etc/ethercat.conf
    domain = mainDevice.createDomain();

    // One sub device at position 1: Beckhoff EL3102 (vendor 0x2, product 0x0c1e3052), a
    // 2-channel analog input terminal. It is input-only, so this example only reads from it.
    SubDeviceConfig sc = mainDevice.configureSubDevice(0, 1, 0x00000002, 0x0c1e3052);
    sc.syncManager(3, Direction.INPUT, WatchdogMode.ENABLE);   // SM3 = inputs (SM2 is outputs on EL31xx)
    sc.pdoAssignClear(3);
    sc.pdoAssignAdd(3, 0x1a03);                  // assign TxPDO 0x1a03 to SM3
    sc.pdoMappingClear(0x1a03);
    // EL3102 revision -0000-0016 and later: 0x1A03 ("AI Compact") maps only the 16-bit value
    // per channel, 0x6000:11 = channel 1 (older revisions carry status + value per channel in
    // 0x1A00/0x1A01). See the Beckhoff EL31xx docs, object 0x6000.
    sc.pdoMappingAdd(0x1a03, 0x6000, 0x11, 16);  // map entry 0x6000:11 (channel 1 value, 16-bit)

    offInValue = sc.registerPdoEntry(0x6000, 0x11, domain);   // byte offset in domain data

    mainDevice.activate();
  }

  @Override
  public void robotPeriodic() {
    mainDevice.receive();
    domain.process();

    ByteBuffer pd = domain.data();               // direct, LITTLE_ENDIAN
    int analogIn = pd.getShort(offInValue);      // read channel 1 (0x6000:11); the EL3102 has no outputs

    domain.queue();
    mainDevice.send();

    MainDeviceState ms = mainDevice.state();
    DomainState ds = domain.state();
    // ... use ms.alStates(), ds.workingCounter() ...
  }

  @Override
  public void close() {                            // TimedRobot is AutoCloseable
    if (mainDevice != null) {
      mainDevice.deactivate();
      mainDevice.close();                          // releases the main device
    }
  }
}
```

Notes:

- **Process data is little-endian.** `EtherCATDomain.data()` returns a direct `ByteBuffer` already ordered
  `LITTLE_ENDIAN`, wrapping the memory returned by `ecrt_domain_data` with capacity `ecrt_domain_size`. Read and
  write it at the byte offsets returned by `SubDeviceConfig.registerPdoEntry(...)`; for bit-level entries use
  `registerPdoEntryDetailed(...)` which also gives you the bit position. Each `data()` call returns a fresh buffer.
- **The `ByteBuffer` from `data()` must not be used after `mainDevice.deactivate()` or `mainDevice.close()`** — IgH
  frees the process-data memory there, and using the buffer afterwards would be a native use-after-free. The same
  applies to the domain and sub device config handles themselves: after `deactivate()`/`close()`, every method on
  `EtherCATDomain` and `SubDeviceConfig` throws an `EtherCATException` instead of touching freed memory.
- The cyclic order is `receive() → domain.process() → read/write domain.data() → domain.queue() → send()`, exactly
  like the IgH `ecrt` examples. Call `mainDevice.setSendInterval(micros)` once if you want the main device to pace
  sends.
- `EtherCATMainDevice` is `AutoCloseable`; `close()` releases the main device (`ecrt_release_master`). Both
  `deactivate()` and `close()` invalidate all domains and sub device configs created from the main device.
- Null/zero handles and negative return codes from the C API become `EtherCATException`s.

## Adding more of the ecrt API later

The SDO/SoE/EoE/CoE/VoE/reg-request/IDN families are deliberately not bound yet, but the code is organized so they
are easy to add. Three steps per function:

1. In `src/main/driver/cpp/EtherCATJNI.cpp`: add a function-pointer field to `EcrtApi` and one `LOAD_SYM(field);`
   line in `loadEcrt()` (the field name must equal the `ecrt_*` suffix).
2. Add a Java `native` method to `EtherCATJNI.java` and the matching `JNI_` wrapper in the same .cpp file.
3. Add the `Java_...` symbol to `src/main/driver/symbols.txt`.

Then expose it on the high-level classes if useful. New functions only need `ecrt.h` (already vendored in
`src/main/driver/include/`); no build-system changes are required.

## License

LGPL-2.1 (see `LICENSE.txt`), matching libethercat's userspace library license.
