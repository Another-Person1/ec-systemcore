package io.github.anotherperson1.ethercat;

import io.github.anotherperson1.ethercat.jni.EtherCATJNI;
import java.util.ArrayList;
import java.util.List;

/**
 * An EtherCAT main device (an {@code ec_master_t*}), requested from the IgH EtherCAT master via
 * {@code ecrt_request_master}.
 *
 * <p>Typical lifecycle, mirroring the C API:
 *
 * <pre>{@code
 * try (EtherCATMainDevice mainDevice = EtherCATMainDevice.requestMainDevice(0)) {
 *   EtherCATDomain domain = mainDevice.createDomain();
 *   SubDeviceConfig sc = mainDevice.configureSubDevice(0, 1, 0x00000002, 0x07d43052);
 *   // ... configure sync managers / PDOs / register PDO entries into domain ...
 *   mainDevice.activate();
 *   // cyclic: mainDevice.receive(); domain.process(); ...read/write domain.data()...; domain.queue(); mainDevice.send();
 * }
 * }</pre>
 *
 * <p>{@link #deactivate()} and {@link #close()} invalidate every {@link EtherCATDomain} and {@link SubDeviceConfig}
 * created from this main device (IgH frees those objects and the process-data memory there), so using them afterwards
 * throws an {@link EtherCATException} instead of touching freed memory.
 *
 * <p>All methods throw {@link EtherCATException} on failure (including when the {@code ethercat-igh} .ipk is not
 * installed, in which case {@code libethercat.so.1} cannot be loaded).
 *
 * <p>This class is not concurrent-safe; the {@code closed} flag is a plain boolean.
 */
public final class EtherCATMainDevice implements AutoCloseable {
  private final long handle;
  private boolean closed = false;
  // Domains/sub device configs created from this main device, so they can be invalidated
  // BEFORE the main device is deactivated/released (which frees them natively).
  private final List<EtherCATDomain> domains = new ArrayList<>();
  private final List<SubDeviceConfig> subDeviceConfigs = new ArrayList<>();

  private EtherCATMainDevice(long handle) {
    this.handle = handle;
  }

  /**
   * Requests a main device, wrapping {@code ecrt_request_master}.
   *
   * @param index index of the main device to request (0 for main device 0, matching {@code MASTER0_DEVICE} in
   *     {@code /etc/ethercat.conf})
   * @return the main device
   * @throws EtherCATException if the main device could not be requested (e.g. the {@code ec_master} module is not loaded
   *     or {@code /dev/EtherCAT<index>} does not exist)
   */
  public static EtherCATMainDevice requestMainDevice(int index) {
    long handle = EtherCATJNI.requestMainDevice(index);
    if (handle == 0) {
      throw new EtherCATException(
          "ecrt_request_master(" + index + ") failed — is the ec_master module loaded and /dev/EtherCAT" + index
              + " present (install and start the ethercat-igh .ipk)?");
    }
    return new EtherCATMainDevice(handle);
  }

  /**
   * Creates a process data domain, wrapping {@code ecrt_master_create_domain}. Must be called before
   * {@link #activate()}.
   *
   * <p>The returned domain becomes invalid when this main device is {@link #deactivate() deactivated} or
   * {@link #close() closed}.
   *
   * @return the new domain
   */
  public EtherCATDomain createDomain() {
    checkOpen();
    long domainHandle = EtherCATJNI.createDomain(handle);
    if (domainHandle == 0) {
      throw new EtherCATException("ecrt_master_create_domain failed");
    }
    EtherCATDomain domain = new EtherCATDomain(this, domainHandle);
    domains.add(domain);
    return domain;
  }

  /**
   * Creates a sub device configuration, wrapping {@code ecrt_master_slave_config}. Must be called before
   * {@link #activate()}.
   *
   * @param alias sub device alias address (0 if none)
   * @param position sub device position in the ring (0 = first sub device after the coupler)
   * @param vendorId expected vendor ID (raw 32-bit pattern, e.g. {@code 0x00000002} for Beckhoff)
   * @param productCode expected product code (raw 32-bit pattern)
   * @return the new sub device configuration
   */
  public SubDeviceConfig configureSubDevice(int alias, int position, int vendorId, int productCode) {
    checkOpen();
    long scHandle = EtherCATJNI.subDeviceConfig(handle, alias, position, vendorId, productCode);
    if (scHandle == 0) {
      throw new EtherCATException(
          "ecrt_master_slave_config failed for alias=" + alias + " position=" + position + " vendorId=0x"
              + Integer.toHexString(vendorId) + " productCode=0x" + Integer.toHexString(productCode)
              + " — no such sub device on the bus?");
    }
    SubDeviceConfig config = new SubDeviceConfig(this, scHandle);
    subDeviceConfigs.add(config);
    return config;
  }

  /**
   * Activates the main device, wrapping {@code ecrt_master_activate}. All domains and sub device configurations must
   * be set up before this call.
   */
  public void activate() {
    checkOpen();
    check(EtherCATJNI.activate(handle), "ecrt_master_activate");
  }

  /**
   * Deactivates the main device, wrapping {@code ecrt_master_deactivate}.
   *
   * <p>IgH frees all domains, sub device configs and the process-data memory here, so every {@link EtherCATDomain} and
   * {@link SubDeviceConfig} created from this main device is invalidated first; using them afterwards throws an
   * {@link EtherCATException}.
   */
  public void deactivate() {
    checkOpen();
    invalidateChildren();
    check(EtherCATJNI.deactivate(handle), "ecrt_master_deactivate");
  }

  /**
   * Sends queued process data frames, wrapping {@code ecrt_master_send}. Call cyclically after
   * {@link EtherCATDomain#queue()}.
   */
  public void send() {
    checkOpen();
    check(EtherCATJNI.send(handle), "ecrt_master_send");
  }

  /**
   * Receives process data frames, wrapping {@code ecrt_master_receive}. Call cyclically before
   * {@link EtherCATDomain#process()}.
   */
  public void receive() {
    checkOpen();
    check(EtherCATJNI.receive(handle), "ecrt_master_receive");
  }

  /**
   * Sets the interval between calls to {@link #send()}, wrapping {@code ecrt_master_set_send_interval}.
   *
   * @param micros send interval in microseconds
   */
  public void setSendInterval(long micros) {
    checkOpen();
    check(EtherCATJNI.setSendInterval(handle, micros), "ecrt_master_set_send_interval");
  }

  /**
   * Reads the main device state, wrapping {@code ecrt_master_state}.
   *
   * @return the current main device state
   */
  public MainDeviceState state() {
    checkOpen();
    int[] out = new int[3];
    int ret = EtherCATJNI.mainDeviceState(handle, out);
    check(ret, "ecrt_master_state");
    return new MainDeviceState(out[0], out[1], out[2] != 0);
  }

  /**
   * Releases the main device, wrapping {@code ecrt_release_master}. Every {@link EtherCATDomain} and
   * {@link SubDeviceConfig} created from this main device is invalidated first (IgH frees them when the main device is
   * released).
   */
  @Override
  public void close() {
    if (!closed) {
      closed = true;
      invalidateChildren();
      EtherCATJNI.releaseMainDevice(handle);
    }
  }

  long handle() {
    return handle;
  }

  boolean isClosed() {
    return closed;
  }

  // Invalidates every tracked domain/sub device config and forgets them. Must run
  // BEFORE ecrt_master_deactivate()/ecrt_release_master(), which free those
  // objects (and the process-data memory) natively.
  private void invalidateChildren() {
    for (EtherCATDomain domain : domains) {
      domain.invalidate();
    }
    for (SubDeviceConfig config : subDeviceConfigs) {
      config.invalidate();
    }
    domains.clear();
    subDeviceConfigs.clear();
  }

  private void checkOpen() {
    if (closed) {
      throw new EtherCATException("main device is already closed");
    }
  }

  static void check(int ret, String what) {
    if (ret != 0) {
      throw new EtherCATException(what + " failed with return code " + ret + " (negative = -errno)");
    }
  }
}
