package io.github.anotherperson1.ethercat.jni;

import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * JNI bridge to the IgH EtherCAT master's {@code libethercat}, used by the {@code io.github.anotherperson1.ethercat}
 * high-level API.
 *
 * <p>The native {@code EtherCATDriver} library does not link against libethercat at build time; it {@code dlopen}s
 * {@code libethercat.so.1} at runtime (the library installed by the {@code ethercat-igh} .ipk on the Systemcore). If
 * that library is missing, every native method below throws {@link io.github.anotherperson1.ethercat.EtherCATException}
 * instead of crashing the JVM.
 *
 * <p>Opaque C handles ({@code ec_master_t*}, {@code ec_domain_t*}, {@code ec_slave_config_t*}) cross JNI as Java
 * {@code long}; {@code 0} means null/failure.
 */
public class EtherCATJNI {
  static boolean libraryLoaded = false;

  /**
   * Helper class for determining whether or not to load the driver on static initialization.
   */
  public static class Helper {
    private static AtomicBoolean extractOnStaticLoad = new AtomicBoolean(true);

    /**
     * Get whether to load the driver on static init.
     *
     * @return true if the driver will load on static init
     */
    public static boolean getExtractOnStaticLoad() {
      return extractOnStaticLoad.get();
    }

    /**
     * Set whether to load the driver on static init.
     *
     * @param load the new value
     */
    public static void setExtractOnStaticLoad(boolean load) {
      extractOnStaticLoad.set(load);
    }
  }

  static {
    if (Helper.getExtractOnStaticLoad()) {
      System.loadLibrary("EtherCATDriver");
      libraryLoaded = true;
    }
  }

  /**
   * Force load the library.
   */
  public static synchronized void forceLoad() {
    if (libraryLoaded) {
      return;
    }
    System.loadLibrary("EtherCATDriver");
    libraryLoaded = true;
  }

  private EtherCATJNI() {}

  // ------------------------------------------------------------------
  // Main device (ecrt_request_master ... ecrt_master_set_send_interval)
  // ------------------------------------------------------------------

  /**
   * Wraps {@code ecrt_request_master}.
   *
   * @param mainDeviceIndex index of the main device to request (0 for main device 0)
   * @return the opaque {@code ec_master_t*} handle, or 0 on failure
   */
  public static native long requestMainDevice(int mainDeviceIndex);

  /**
   * Wraps {@code ecrt_release_master}.
   *
   * @param mainDevice the main device handle
   */
  public static native void releaseMainDevice(long mainDevice);

  /**
   * Wraps {@code ecrt_master_create_domain}.
   *
   * @param mainDevice the main device handle
   * @return the opaque {@code ec_domain_t*} handle, or 0 on failure
   */
  public static native long createDomain(long mainDevice);

  /**
   * Wraps {@code ecrt_master_slave_config}.
   *
   * @param mainDevice the main device handle
   * @param alias sub device alias
   * @param position sub device position in the ring
   * @param vendorId expected vendor ID (raw 32-bit pattern)
   * @param productCode expected product code (raw 32-bit pattern)
   * @return the opaque {@code ec_slave_config_t*} handle, or 0 on failure
   */
  public static native long subDeviceConfig(long mainDevice, int alias, int position, int vendorId, int productCode);

  /**
   * Wraps {@code ecrt_master_activate}.
   *
   * @param mainDevice the main device handle
   * @return 0 on success, negative errno otherwise
   */
  public static native int activate(long mainDevice);

  /**
   * Wraps {@code ecrt_master_deactivate}.
   *
   * @param mainDevice the main device handle
   * @return 0 on success, negative errno otherwise
   */
  public static native int deactivate(long mainDevice);

  /**
   * Wraps {@code ecrt_master_send}.
   *
   * @param mainDevice the main device handle
   * @return 0 on success, negative errno otherwise
   */
  public static native int send(long mainDevice);

  /**
   * Wraps {@code ecrt_master_receive}.
   *
   * @param mainDevice the main device handle
   * @return 0 on success, negative errno otherwise
   */
  public static native int receive(long mainDevice);

  /**
   * Wraps {@code ecrt_master_state}. Fills {@code state[0..2]} with {@code slaves_responding}, {@code al_states},
   * {@code link_up} from {@code ec_master_state_t}.
   *
   * @param mainDevice the main device handle
   * @param state output array of at least 3 ints
   * @return 0 on success, negative errno otherwise
   */
  public static native int mainDeviceState(long mainDevice, int[] state);

  /**
   * Wraps {@code ecrt_master_set_send_interval}.
   *
   * @param mainDevice the main device handle
   * @param sendIntervalUs send interval in microseconds
   * @return 0 on success, negative errno otherwise
   */
  public static native int setSendInterval(long mainDevice, long sendIntervalUs);

  // ------------------------------------------------------------------
  // Sub device configuration / PDO mapping
  // ------------------------------------------------------------------

  /**
   * Wraps {@code ecrt_slave_config_sync_manager}.
   *
   * @param subDeviceConfig the sub device config handle
   * @param syncIndex sync manager index
   * @param direction {@code ec_direction_t} value (see {@link io.github.anotherperson1.ethercat.Direction})
   * @param watchdogMode {@code ec_watchdog_mode_t} value (see {@link io.github.anotherperson1.ethercat.WatchdogMode})
   * @return 0 on success, negative errno otherwise
   */
  public static native int syncManager(long subDeviceConfig, int syncIndex, int direction, int watchdogMode);

  /**
   * Wraps {@code ecrt_slave_config_pdo_assign_clear}.
   *
   * @param subDeviceConfig the sub device config handle
   * @param syncIndex sync manager index
   * @return 0 on success, negative errno otherwise
   */
  public static native int pdoAssignClear(long subDeviceConfig, int syncIndex);

  /**
   * Wraps {@code ecrt_slave_config_pdo_assign_add}.
   *
   * @param subDeviceConfig the sub device config handle
   * @param syncIndex sync manager index
   * @param pdoIndex index of the PDO to assign
   * @return 0 on success, negative errno otherwise
   */
  public static native int pdoAssignAdd(long subDeviceConfig, int syncIndex, int pdoIndex);

  /**
   * Wraps {@code ecrt_slave_config_pdo_mapping_clear}.
   *
   * @param subDeviceConfig the sub device config handle
   * @param pdoIndex index of the PDO
   * @return 0 on success, negative errno otherwise
   */
  public static native int pdoMappingClear(long subDeviceConfig, int pdoIndex);

  /**
   * Wraps {@code ecrt_slave_config_pdo_mapping_add}.
   *
   * @param subDeviceConfig the sub device config handle
   * @param pdoIndex index of the PDO
   * @param entryIndex index of the PDO entry
   * @param entrySubindex subindex of the PDO entry
   * @param bitLength size of the PDO entry in bits
   * @return 0 on success, negative errno otherwise
   */
  public static native int pdoMappingAdd(long subDeviceConfig, int pdoIndex, int entryIndex, int entrySubindex, int bitLength);

  /**
   * Wraps {@code ecrt_slave_config_reg_pdo_entry}.
   *
   * @param subDeviceConfig the sub device config handle
   * @param entryIndex index of the PDO entry to register
   * @param entrySubindex subindex of the PDO entry to register
   * @param domain the domain handle to register into
   * @param bitPositionOut optional (may be null) 1-element output array; receives the bit position written by the C
   *     out-parameter
   * @return the byte offset of the entry in the domain's process data (&gt;= 0), or a negative errno
   */
  public static native int regPdoEntry(long subDeviceConfig, int entryIndex, int entrySubindex, long domain, int[] bitPositionOut);

  /**
   * Wraps {@code ecrt_slave_config_state}. Fills {@code state[0..2]} with {@code online}, {@code operational},
   * {@code al_state} from {@code ec_slave_config_state_t}.
   *
   * @param subDeviceConfig the sub device config handle
   * @param state output array of at least 3 ints
   * @return 0 on success, negative errno otherwise
   */
  public static native int subDeviceConfigState(long subDeviceConfig, int[] state);

  // ------------------------------------------------------------------
  // Domain
  // ------------------------------------------------------------------

  /**
   * Wraps {@code ecrt_domain_data} + {@code ecrt_domain_size}: returns a direct {@link ByteBuffer} wrapping the
   * domain's process data memory, with capacity {@code ecrt_domain_size}.
   *
   * @param domain the domain handle
   * @return a direct ByteBuffer over the process data, or null if the domain has no data (e.g. main device not activated)
   */
  public static native ByteBuffer domainData(long domain);

  /**
   * Wraps {@code ecrt_domain_size}.
   *
   * @param domain the domain handle
   * @return the size of the domain's process data in bytes
   */
  public static native long domainSize(long domain);

  /**
   * Wraps {@code ecrt_domain_process}.
   *
   * @param domain the domain handle
   * @return 0 on success, negative errno otherwise
   */
  public static native int domainProcess(long domain);

  /**
   * Wraps {@code ecrt_domain_queue}.
   *
   * @param domain the domain handle
   * @return 0 on success, negative errno otherwise
   */
  public static native int domainQueue(long domain);

  /**
   * Wraps {@code ecrt_domain_state}. Fills {@code state[0..2]} with {@code working_counter}, {@code wc_state},
   * {@code redundancy_active} from {@code ec_domain_state_t}.
   *
   * @param domain the domain handle
   * @param state output array of at least 3 ints
   * @return 0 on success, negative errno otherwise
   */
  public static native int domainState(long domain, int[] state);
}
