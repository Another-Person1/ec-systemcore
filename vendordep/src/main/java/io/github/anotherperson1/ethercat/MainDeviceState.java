package io.github.anotherperson1.ethercat;

/**
 * Snapshot of {@code ec_master_state_t}, returned by {@link EtherCATMainDevice#state()}.
 *
 * @param subDevicesResponding sum of responding sub devices on all Ethernet devices
 * @param alStates application-layer states of all sub devices, coded in the lower 4 bits: bit 0 = INIT, bit 1 = PREOP,
 *     bit 2 = SAFEOP, bit 3 = OP (a set bit means at least one sub device is in that state)
 * @param linkUp true if at least one Ethernet link is up
 */
public record MainDeviceState(int subDevicesResponding, int alStates, boolean linkUp) {
  /** AL state bit for INIT (bit 0 of {@link #alStates()}). */
  public static final int AL_INIT = 0x1;
  /** AL state bit for PREOP (bit 1 of {@link #alStates()}). */
  public static final int AL_PREOP = 0x2;
  /** AL state bit for SAFEOP (bit 2 of {@link #alStates()}). */
  public static final int AL_SAFEOP = 0x4;
  /** AL state bit for OP (bit 3 of {@link #alStates()}). */
  public static final int AL_OP = 0x8;

  /** Whether any sub device is in OP. */
  public boolean isOperational() {
    return (alStates & AL_OP) != 0;
  }
}
