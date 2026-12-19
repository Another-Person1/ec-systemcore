# Project guidance

## What this repository is

Upstream IgH EtherCAT master from the `stable-1.6` branch at `1.6.13-12-g0ea0fbb` (12
commits after the 1.6.13 tag; version string 1.6.13), with no source changes. Six
documentation-only upstream entries are absent (two PDFs, three `documentation/` Makefiles,
the `doxygen-layout` submodule). On top of that sits packaging under `systemcore/` that
builds an installable `.ipk` for the FRC Systemcore controller (Raspberry Pi CM5, aarch64,
Limelight OS). The package ships the `ec_master` and `ec_generic` kernel modules, the
`ethercat` CLI, `libethercat` with headers, and upstream's `ethercatctl` / `ethercat.conf` /
`ethercat.service`.

## Rules

- Do not modify upstream sources, `Kbuild.in`, `Makefile.am`, `configure.ac` or `script/`.
  All Systemcore work lives in `systemcore/`, `vendordep/`, `.github/workflows/systemcore.yml`,
  `systemcore-porting.md` and this file.
- Files under `systemcore/` must have LF line endings (enforced by `.gitattributes`).
  Scripts that run on the target (`control/*`, `ethercat-wait-device`) are POSIX `sh`;
  `build.sh` is `bash`.
- Never commit build outputs, downloaded SDKs or generated autotools files. `dist/` is ignored.
- Get the SDK and kernel tree only from
  `https://github.com/LimelightVision/systemcore-os-public/releases`, pinned by tag and
  SHA-256 in `systemcore/releases.env`. Never use `latest` or Raspberry Pi OS headers.
- Kernel modules load only on the exact kernel they were built for. One IPK per hardware
  variant (alpha, beta) and OS release; rebuild after every OS update. Official units use
  the beta image, so the `beta` IPK covers both; there is no third variant.
- Only the generic Ethernet driver is built. IgH has no native driver for the CM5 NIC
  (`macb`) on kernel 6.12.
- Installing the package must not start or enable anything. The user picks a dedicated
  wired interface in `/etc/ethercat.conf`; never default to the robot network interface.
- EtherCAT outputs are not tied to FRC enable/disable, brownout or comms loss. Do not claim
  FRC safety integration. The package deliberately has no actuator control or heartbeat.
  The only allowed statement about competition use is the conditional one in
  `systemcore/README.md`: not for controlling actuators, and subject to the current Game Manual.

## Layout

| Path | Purpose |
|---|---|
| `systemcore/releases.env` | Pinned OS release, asset names, SHA-256, package revision |
| `systemcore/build.sh <alpha\|beta>` | Download, verify, cross-build, stage and pack the IPK |
| `systemcore/control/` | opkg control file and lifecycle script templates (`@VERSION@`, `@VARIANT@`, `@KREL@`) |
| `systemcore/ethercat-wait-device`, `10-systemcore.conf` | Waits for the configured adapter before the service starts |
| `systemcore/Dockerfile`, `docker-build.ps1` | Local build on Windows through Docker Desktop |
| `.github/workflows/systemcore.yml` | Builds both variants and uploads the IPKs |
| `systemcore-porting.md` | Generic, project-independent guide to building IPKs for Systemcore; keep it free of references to this repository |
| `vendordep/` | WPILib Java vendordep: Java + JNI wrapper over libethercat; depends on the installed .ipk |

## How the build works (things that are easy to break)

- The build host must be x86-64 Linux with glibc >= 2.38 (Ubuntu 24.04).
- `build.sh` builds from a fresh `git clone` of **committed HEAD** with LF endings, because
  Windows checkouts are CRLF. Uncommitted changes to upstream sources are not built;
  files in `systemcore/` are read directly, so uncommitted packaging changes are.
- Configure and build happen in-tree in that clone: IgH's Kbuild files set
  `src := @abs_srcdir@`, so a separate build directory fails.
- Upstream `bootstrap` is not executable in git; it is run as `bash ./bootstrap`.
- Modules are installed under `usr/lib/modules/<kernel>/extra/` because the target is
  merged-usr (`build.sh` detects this from the SDK sysroot).
- The IPK is an `ar` archive with members `debian-binary`, `control.tar.gz`, `data.tar.gz`,
  in that order, matching Limelight's published example package.
- Bump `SC_PKG_REV` in `releases.env` whenever package contents change; reset it to 1 and
  update tags and hashes when moving to a new OS release.
- In the workflow, the `runner` context is not available in job-level `env`; GitHub rejects
  the whole file. Use `$RUNNER_TEMP` inside `run:` steps instead.

## Commands

```powershell
./systemcore/docker-build.ps1 beta    # or alpha; output in dist/
```

```sh
bash systemcore/build.sh beta         # on x86-64 Ubuntu 24.04
bash -n systemcore/build.sh
for f in systemcore/control/preinst systemcore/control/postinst \
         systemcore/control/prerm systemcore/control/postrm systemcore/ethercat-wait-device; do
    sh -n "$f"    # sh -n checks only its first file argument
done
```

## Reporting

Keep these evidence levels separate when describing results:

1. Static checks (syntax, line endings).
2. A real cross-build that produced an IPK, with module vermagic matching the kernel release.
3. Installation and operation on a physical Systemcore: package manager accepts the IPK,
   modules load, service starts, `ethercat master` / `ethercat slaves` work.

As of 2026-12-18, `releases.env` pins OS 2027.1.0 (beta-release-271, alpha-441). Levels 1 and
2 are done for both variants in GitHub Actions (kernel `6.12.121-v8-16k`). Level 3 is
partly done for 2027.1.0: on a physical Systemcore, `ethercat master` shows Master0 idle with
a USB Ethernet adapter attached as main device (link down, no slaves connected). Not yet
tested on 2027.1.0: link up with slaves, two buses, the redundant ring. The results below are
for release 18.

As of 2026-11-12, levels 1 and 2 are done for release 18 (alpha and beta, kernel
`6.12.112-v8-16k`), both locally in Docker and in GitHub Actions.

As of 2026-11-21, level 3 is partly done for the beta IPK on a physical Systemcore (beta OS image, release 18) with a USB
Ethernet adapter (Realtek, interface `ethadapt0`). The web UI accepted the IPK. `ec_master`
and `ec_generic` load (`dmesg` shows master 1.6.13 at `92178aa`, the adapter accepted as main
device for master 0, and the EtherCAT-IDLE thread started). `ethercat.service` starts, and
`ethercat master` reports the device as attached. A second setup with two separate buses
also works. Two Realtek USB Ethernet adapters were used: `ethadapt0` as `MASTER0_DEVICE` and
`ethadapt1` as `MASTER1_DEVICE`, both listed in `UPDOWN_INTERFACES`. `ethercat master` shows
Master0 and Master1, each with its adapter attached as main device. Not yet tested: link up
with EtherCAT slaves connected, `ethercat slaves`, and the redundant ring (`MASTER0_BACKUP`).
