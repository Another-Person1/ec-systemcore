package io.github.anotherperson1.ethercat;

/**
 * Watchdog mode of a sync manager, mapping to {@code ec_watchdog_mode_t} in ecrt.h.
 *
 * <p>The numeric values match the C enum exactly: {@code EC_WD_DEFAULT = 0}, {@code EC_WD_ENABLE = 1},
 * {@code EC_WD_DISABLE = 2}.
 */
public enum WatchdogMode {
  /** Use the default setting of the sync manager ({@code EC_WD_DEFAULT}). */
  DEFAULT(0),
  /** Enable the watchdog ({@code EC_WD_ENABLE}). */
  ENABLE(1),
  /** Disable the watchdog ({@code EC_WD_DISABLE}). */
  DISABLE(2);

  private final int nativeValue;

  WatchdogMode(int nativeValue) {
    this.nativeValue = nativeValue;
  }

  /** The {@code ec_watchdog_mode_t} value passed across JNI. */
  int nativeValue() {
    return nativeValue;
  }
}
