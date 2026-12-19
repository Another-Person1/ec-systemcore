package io.github.anotherperson1.ethercat;

/**
 * Direction of a sync manager, mapping to {@code ec_direction_t} in ecrt.h.
 *
 * <p>The numeric values match the C enum exactly: {@code EC_DIR_INVALID = 0}, {@code EC_DIR_OUTPUT = 1},
 * {@code EC_DIR_INPUT = 2}.
 */
public enum Direction {
  /** Values read by the main device ({@code EC_DIR_INPUT}). */
  INPUT(2),
  /** Values written by the main device ({@code EC_DIR_OUTPUT}). */
  OUTPUT(1);

  private final int nativeValue;

  Direction(int nativeValue) {
    this.nativeValue = nativeValue;
  }

  /** The {@code ec_direction_t} value passed across JNI. */
  int nativeValue() {
    return nativeValue;
  }
}
