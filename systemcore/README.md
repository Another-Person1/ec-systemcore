# EtherCAT for Systemcore

This package brings IgH EtherCAT Master 1.6.13 to the FRC Systemcore. It
includes the kernel modules, the `ethercat` command, the C library and headers,
and a systemd service. It uses the generic Ethernet driver (`ec_generic`).

> [!IMPORTANT]
> EtherCAT outputs do not follow FRC enable and disable, brownout, or loss of
> communications. The package provides no actuator control or heartbeat. For
> competition use, use it only for purposes other than controlling actuators
> and follow the current season's FRC Game Manual.

## Choose the right package

The current packages are for Limelight OS 2027.1.0. Pick the IPK for your
hardware:

| Systemcore hardware | IPK variant | OS release |
| --- | --- | --- |
| Official units | `beta` | [2027.1.0 (271)](https://github.com/LimelightVision/systemcore-os-public/releases/tag/limelightosr-2027.1.0-beta-release-271) |
| Beta units | `beta` | [2027.1.0 (271)](https://github.com/LimelightVision/systemcore-os-public/releases/tag/limelightosr-2027.1.0-beta-release-271) |
| Alpha units (original hardware, no configuration buttons) | `alpha` | [2027.1.0 (441)](https://github.com/LimelightVision/systemcore-os-public/releases/tag/limelightosr-2027.1.0-alpha-441) |

Limelight publishes one image for official and beta units, so both use the
`beta` IPK.

The kernel modules require the exact kernel release they were built for.
Packages with `sc18` in the version are for OS release 18 and are incompatible
with 2027.1.0. Get or build a matching IPK after every OS update.

Alpha and beta can share the same kernel release, so the installer's kernel
check cannot tell those packages apart. Check the variant in the filename
before uploading it.

In the repository's **Actions** tab, download the artifact from a successful
**Systemcore IPK** run. You can also [build the package locally](#build-locally).

## Install and configure

1. If you're replacing an installed package, stop the service as root:

   ```sh
   systemctl stop ethercat.service
   ```

   The pre-install hook rejects the install if `ec_master` is still loaded.
   Both install hooks check the kernel release, since the web UI may skip the
   pre-install hook.

2. In the Systemcore web UI, select **Add Package** and upload the matching
   IPK. Installation leaves service startup and enablement up to you.
3. Connect a dedicated wired Ethernet adapter and run `ip link` to find its
   interface name.
4. As root, edit `/etc/ethercat.conf`. For example, if your adapter appears as
   `ethadapt0`, use:

   ```sh
   MASTER0_DEVICE="ethadapt0"
   UPDOWN_INTERFACES="ethadapt0"
   DEVICE_MODULES="generic"
   ```

   You can also identify the adapter by MAC address in `MASTER0_DEVICE`.
   Always use the interface name in `UPDOWN_INTERFACES`. The package grants
   EtherCAT device access to the `systemcore` group through udev.

> [!IMPORTANT]
> Keep the onboard Ethernet port reserved for the robot network when it
> connects to the radio. Use a separate adapter for EtherCAT. The generic
> driver can use the onboard port on a bench where that port is free of robot
> network traffic.

For two independent buses, set `MASTER1_DEVICE` to the second dedicated
adapter and list both interface names in `UPDOWN_INTERFACES`.

## Start and check the service

Run these commands as root. The first starts the service now and enables it
at boot.

```sh
systemctl enable --now ethercat.service
ethercat master
ethercat slaves
```

Check that `ethercat master` shows the expected adapter for each master. With
EtherCAT devices connected, use `ethercat slaves` to check which devices the
master sees. If startup fails, check the service log and kernel messages:

```sh
journalctl -u ethercat.service -b
dmesg
```

### Adapter startup timing

The service waits up to 30 seconds for the configured adapters before loading
the driver. The driver can only use adapters that already exist when it
loads.

The wait helper checks each configured `MASTER<n>_DEVICE` and
`MASTER<n>_BACKUP` in order. It matches interface names or MAC addresses and
ignores letter case in MAC addresses. It stops at the first empty
`MASTER<n>_DEVICE`, just as `ethercatctl` does. If `MASTER0_DEVICE` is empty,
`ethercatctl` reports the missing setting.

Set `ETHERCAT_WAIT_SECONDS` in `/etc/ethercat.conf` to change the wait. It
accepts whole seconds from 0 to 86400. The systemd drop-in
`/etc/systemd/system/ethercat.service.d/10-systemcore.conf` sets
`TimeoutStartSec=60` for the entire startup. If you need a longer wait, make
sure the systemd timeout also leaves time for the rest of startup.

## Uninstall

Run as root:

```sh
opkg remove ethercat-igh
```

The removal hook attempts to stop the service. If `ec_master` or `ec_generic`
is still loaded, it reports the remaining modules and stops the removal.
The hook attempts to disable the service on removal. Upgrades preserve the
service's enabled state. The package marks `/etc/ethercat.conf` as an opkg
configuration file so opkg can preserve local edits.

## What has been tested

Both alpha and beta IPKs were cross-built for Limelight OS 2027.1.0 (kernel
`6.12.121-v8-16k`). On a physical Systemcore running 2027.1.0, `ethercat master`
showed the USB Ethernet adapter attached to Master0, with no EtherCAT devices
connected.

Both variants were also cross-built for Limelight OS release 18
(kernel `6.12.112-v8-16k`).

On November 21, 2026, a physical beta Systemcore running release 18 accepted
the IPK through the web UI. Both kernel modules loaded, the service started,
and `ethercat master` showed the attached Realtek USB Ethernet adapter. A
second setup confirmed that two masters could each attach to their own
Realtek USB Ethernet adapter.

Hardware testing is still pending for connected EtherCAT slaves, redundant
rings (`MASTER0_BACKUP`), and the alpha IPK.

## Build the package

### Build locally

On an x86-64 host with Docker Desktop running Linux containers and PowerShell
7, run this from the repository root:

```powershell
./systemcore/docker-build.ps1 beta
```

Use `beta` for official and beta units, or `alpha` for alpha units. The package is written to
`dist/ethercat-igh_<version>_<variant>.ipk`. Versions follow
`<upstream>-sc<os release>.<package revision>`, such as `1.6.13-sc2027.1.0.1`.

The Docker build mounts the repository read-only and keeps downloaded and
extracted SDK and kernel files in the `ec-systemcore-cache` volume.

You can also build directly on x86-64 Linux with glibc 2.38 or later, such as
Ubuntu 24.04. Install the dependencies listed in the [Dockerfile](Dockerfile),
then run:

```sh
bash systemcore/build.sh beta
```

| Variable | Overrides |
| --- | --- |
| `SC_CACHE` | Download and extraction cache |
| `SC_WORK` | Build work directory |
| `SC_OUT` | Package output directory |
| `JOBS` | Parallel build job count |

The build checks out committed `HEAD` with LF line endings for the upstream
source tree. It uses the packaging files directly from your working tree.
Work directories are kept so you can inspect the build logs.

### Build in GitHub Actions

The [Systemcore IPK workflow](../.github/workflows/systemcore.yml) builds both
variants on pushes to `main`, on pull requests, and when run manually.
Download the artifact for your hardware variant from the workflow run.
The workflow caches verified download archives and uploads available
`config.log` and `build.log` files when a build fails.

### Update the OS release

Update `SC_OS_RELEASE` and both variants' tags, asset names, and SHA-256
checksums in [`releases.env`](releases.env). Get the SDK and prepared kernel
tree from the pinned Limelight OS release. Use each asset's digest without
the `sha256:` prefix. Reset `SC_PKG_REV` to `1` and rebuild both variants.
For package changes within the same OS release, increment `SC_PKG_REV`.
