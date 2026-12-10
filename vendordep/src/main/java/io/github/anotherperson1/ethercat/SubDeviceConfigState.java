package io.github.anotherperson1.ethercat;

/**
 * Snapshot of {@code ec_slave_config_state_t}, returned by {@link SubDeviceConfig#state()}.
 *
 * @param online the sub device is online
 * @param operational the sub device was brought into OP state using this configuration
 * @param alState the application-layer state of the sub device, coded one bit per state: 1 = INIT, 2 = PREOP, 4 = SAFEOP,
 *     8 = OP
 */
public record SubDeviceConfigState(boolean online, boolean operational, int alState) {
  /** AL state value for INIT. */
  public static final int AL_INIT = 1;
  /** AL state value for PREOP. */
  public static final int AL_PREOP = 2;
  /** AL state value for SAFEOP. */
  public static final int AL_SAFEOP = 4;
  /** AL state value for OP. */
  public static final int AL_OP = 8;
}
