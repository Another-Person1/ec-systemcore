package io.github.anotherperson1.ethercat;

/**
 * Runtime exception thrown by the EtherCAT-IgH vendordep, e.g. when the {@code ethercat-igh} .ipk is not installed on
 * the Systemcore (so {@code libethercat.so.1} cannot be loaded), when a C handle is null, or when an {@code ecrt_*}
 * call returns a negative errno.
 */
public class EtherCATException extends RuntimeException {
  public EtherCATException(String message) {
    super(message);
  }

  public EtherCATException(String message, Throwable cause) {
    super(message, cause);
  }
}
