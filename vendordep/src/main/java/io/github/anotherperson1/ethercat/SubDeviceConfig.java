package io.github.anotherperson1.ethercat;

import io.github.anotherperson1.ethercat.jni.EtherCATJNI;

/**
 * A sub device configuration (an {@code ec_slave_config_t*}), created by
 * {@link EtherCATMainDevice#configureSubDevice(int, int, int, int)}.
 *
 * <p>Used before {@link EtherCATMainDevice#activate()} to configure sync managers, PDO assignment/mapping, and to
 * register PDO entries into a domain. Method names mirror the {@code ecrt_slave_config_*} C API so the IgH
 * documentation transfers directly.
 *
 * <p>The sub device config is owned by its {@link EtherCATMainDevice}: when the main device is
 * {@link EtherCATMainDevice#deactivate() deactivated} or {@link EtherCATMainDevice#close() closed}, IgH frees the
 * sub device config, and every method here throws an {@link EtherCATException}.
 *
 * <p>This class is not concurrent-safe; the validity flag is a plain boolean.
 */
public final class SubDeviceConfig {
  private final EtherCATMainDevice mainDevice;
  private final long handle;
  // Set by EtherCATMainDevice before the main device is deactivated/released (IgH then
  // frees the sub device config). Plain boolean, not synchronized.
  private boolean invalid = false;

  SubDeviceConfig(EtherCATMainDevice mainDevice, long handle) {
    this.mainDevice = mainDevice;
    this.handle = handle;
  }

  /** Called by {@link EtherCATMainDevice} before it is deactivated or released, marking this sub device config invalid. */
  void invalidate() {
    invalid = true;
  }

  /**
   * Configures a sync manager, wrapping {@code ecrt_slave_config_sync_manager}.
   *
   * @param index sync manager index (must be &lt; 16, {@code EC_MAX_SYNC_MANAGERS})
   * @param dir direction of the sync manager
   * @param watchdogMode watchdog mode of the sync manager
   * @throws EtherCATException if the sub device config was used after the main device was closed or deactivated
   */
  public void syncManager(int index, Direction dir, WatchdogMode watchdogMode) {
    checkValid();
    EtherCATMainDevice.check(
        EtherCATJNI.syncManager(handle, index, dir.nativeValue(), watchdogMode.nativeValue()),
        "ecrt_slave_config_sync_manager");
  }

  /**
   * Clears the default PDO assignment of a sync manager, wrapping {@code ecrt_slave_config_pdo_assign_clear}.
   *
   * @param syncManager sync manager index
   * @throws EtherCATException if the sub device config was used after the main device was closed or deactivated
   */
  public void pdoAssignClear(int syncManager) {
    checkValid();
    EtherCATMainDevice.check(EtherCATJNI.pdoAssignClear(handle, syncManager), "ecrt_slave_config_pdo_assign_clear");
  }

  /**
   * Adds a PDO to a sync manager's assignment, wrapping {@code ecrt_slave_config_pdo_assign_add}.
   *
   * @param syncManager sync manager index
   * @param pdoIndex index of the PDO to assign
   * @throws EtherCATException if the sub device config was used after the main device was closed or deactivated
   */
  public void pdoAssignAdd(int syncManager, int pdoIndex) {
    checkValid();
    EtherCATMainDevice.check(EtherCATJNI.pdoAssignAdd(handle, syncManager, pdoIndex), "ecrt_slave_config_pdo_assign_add");
  }

  /**
   * Clears the default mapping of a PDO, wrapping {@code ecrt_slave_config_pdo_mapping_clear}.
   *
   * @param pdoIndex index of the PDO
   * @throws EtherCATException if the sub device config was used after the main device was closed or deactivated
   */
  public void pdoMappingClear(int pdoIndex) {
    checkValid();
    EtherCATMainDevice.check(EtherCATJNI.pdoMappingClear(handle, pdoIndex), "ecrt_slave_config_pdo_mapping_clear");
  }

  /**
   * Adds a PDO entry to a PDO's mapping, wrapping {@code ecrt_slave_config_pdo_mapping_add}.
   *
   * @param pdoIndex index of the PDO
   * @param entryIndex index of the PDO entry
   * @param entrySubindex subindex of the PDO entry
   * @param bitLength size of the PDO entry in bits
   * @throws EtherCATException if the sub device config was used after the main device was closed or deactivated
   */
  public void pdoMappingAdd(int pdoIndex, int entryIndex, int entrySubindex, int bitLength) {
    checkValid();
    EtherCATMainDevice.check(
        EtherCATJNI.pdoMappingAdd(handle, pdoIndex, entryIndex, entrySubindex, bitLength),
        "ecrt_slave_config_pdo_mapping_add");
  }

  /**
   * Registers a PDO entry into a domain, wrapping {@code ecrt_slave_config_reg_pdo_entry}.
   *
   * @param entryIndex index of the PDO entry to register
   * @param entrySubindex subindex of the PDO entry to register
   * @param domain the domain to register into
   * @return the byte offset of the entry within the domain's process data
   * @throws EtherCATException if registration failed (negative return code), or if the sub device config was used after
   *     the main device was closed or deactivated
   */
  public int registerPdoEntry(int entryIndex, int entrySubindex, EtherCATDomain domain) {
    checkValid();
    return registerPdoEntryDetailed(entryIndex, entrySubindex, domain).offset();
  }

  /**
   * Like {@link #registerPdoEntry(int, int, EtherCATDomain)}, but also surfaces the bit position written by the C
   * out-parameter (for bit-level PDO entries).
   *
   * @param entryIndex index of the PDO entry to register
   * @param entrySubindex subindex of the PDO entry to register
   * @param domain the domain to register into
   * @return the byte offset and bit position of the entry within the domain's process data
   * @throws EtherCATException if registration failed (negative return code), or if the sub device config was used after
   *     the main device was closed or deactivated
   */
  public PdoEntryRegistration registerPdoEntryDetailed(int entryIndex, int entrySubindex, EtherCATDomain domain) {
    checkValid();
    int[] bitPositionOut = new int[1];
    int offset = EtherCATJNI.regPdoEntry(handle, entryIndex, entrySubindex, domain.handle(), bitPositionOut);
    if (offset < 0) {
      throw new EtherCATException(
          "ecrt_slave_config_reg_pdo_entry(0x" + Integer.toHexString(entryIndex) + ", " + entrySubindex
              + ") failed with return code " + offset + " (negative = -errno)");
    }
    return new PdoEntryRegistration(offset, bitPositionOut[0]);
  }

  /**
   * Reads the sub device configuration state, wrapping {@code ecrt_slave_config_state}.
   *
   * @return the current sub device config state
   * @throws EtherCATException if the sub device config was used after the main device was closed or deactivated
   */
  public SubDeviceConfigState state() {
    checkValid();
    int[] out = new int[3];
    int ret = EtherCATJNI.subDeviceConfigState(handle, out);
    EtherCATMainDevice.check(ret, "ecrt_slave_config_state");
    return new SubDeviceConfigState(out[0] != 0, out[1] != 0, out[2]);
  }

  long handle() {
    return handle;
  }

  private void checkValid() {
    if (invalid || mainDevice.isClosed()) {
      throw new EtherCATException(
          "SubDeviceConfig used after the main device was closed or deactivated — the sub device config handle is no"
              + " longer valid");
    }
  }
}
