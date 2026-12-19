package io.github.anotherperson1.ethercat;

import io.github.anotherperson1.ethercat.jni.EtherCATJNI;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * A process data domain (an {@code ec_domain_t*}), created by {@link EtherCATMainDevice#createDomain()}.
 *
 * <p>{@link #data()} exposes the domain's process data as a direct {@link ByteBuffer} ordered
 * {@link ByteOrder#LITTLE_ENDIAN} — EtherCAT process data is little-endian — so sensor inputs can be read and
 * non-actuator outputs written symmetrically with ordinary {@code get*}/{@code put*} calls at the byte offsets
 * returned by {@link SubDeviceConfig#registerPdoEntry(int, int, EtherCATDomain)}.
 *
 * <p>The domain is owned by its {@link EtherCATMainDevice}: when the main device is
 * {@link EtherCATMainDevice#deactivate() deactivated} or {@link EtherCATMainDevice#close() closed}, IgH frees the
 * domain and its process-data memory, and every method here throws an {@link EtherCATException}. In particular, a
 * {@link ByteBuffer} returned by {@link #data()} must NOT be used after the main device was deactivated or closed.
 *
 * <p>This class is not concurrent-safe; the validity flag is a plain boolean.
 */
public final class EtherCATDomain {
  private final EtherCATMainDevice mainDevice;
  private final long handle;
  // Set by EtherCATMainDevice before the main device is deactivated/released (IgH then
  // frees the domain and its process data). Plain boolean, not synchronized.
  private boolean invalid = false;

  EtherCATDomain(EtherCATMainDevice mainDevice, long handle) {
    this.mainDevice = mainDevice;
    this.handle = handle;
  }

  /**
   * Called by {@link EtherCATMainDevice} before it is deactivated or released, marking this domain invalid. Any cached
   * process-data buffer is dropped; {@link #data()} returns a fresh buffer on every call, so there is none cached
   * here.
   */
  void invalidate() {
    invalid = true;
  }

  /**
   * Returns the domain's process data as a direct little-endian {@link ByteBuffer}, wrapping
   * {@code ecrt_domain_data} with capacity {@code ecrt_domain_size}. A fresh buffer is created on every call — do
   * not cache it across the main device lifecycle.
   *
   * <p>The returned buffer wraps memory owned by the main device. It must NOT be used after
   * {@link EtherCATMainDevice#deactivate()} or {@link EtherCATMainDevice#close()} — IgH frees the process-data memory
   * there, and using the buffer afterwards is a native use-after-free.
   *
   * @return the process data buffer
   * @throws EtherCATException if the domain has no process data (e.g. the main device is not activated yet), or if the
   *     domain was used after the main device was closed or deactivated
   */
  public ByteBuffer data() {
    checkValid();
    ByteBuffer buffer = EtherCATJNI.domainData(handle);
    if (buffer == null) {
      throw new EtherCATException(
          "ecrt_domain_data returned null — is the main device activated and are PDO entries registered?");
    }
    return buffer.order(ByteOrder.LITTLE_ENDIAN);
  }

  /**
   * Returns the size of the domain's process data in bytes, wrapping {@code ecrt_domain_size}.
   *
   * @return process data size in bytes
   * @throws EtherCATException if the domain was used after the main device was closed or deactivated
   */
  public long size() {
    checkValid();
    return EtherCATJNI.domainSize(handle);
  }

  /**
   * Copies received process data into the domain, wrapping {@code ecrt_domain_process}. Call after
   * {@link EtherCATMainDevice#receive()}.
   *
   * @throws EtherCATException if the domain was used after the main device was closed or deactivated
   */
  public void process() {
    checkValid();
    EtherCATMainDevice.check(EtherCATJNI.domainProcess(handle), "ecrt_domain_process");
  }

  /**
   * Queues the domain's process data for the next {@link EtherCATMainDevice#send()}, wrapping
   * {@code ecrt_domain_queue}.
   *
   * @throws EtherCATException if the domain was used after the main device was closed or deactivated
   */
  public void queue() {
    checkValid();
    EtherCATMainDevice.check(EtherCATJNI.domainQueue(handle), "ecrt_domain_queue");
  }

  /**
   * Reads the domain state, wrapping {@code ecrt_domain_state}.
   *
   * @return the current domain state (working counter etc. of the last exchange)
   * @throws EtherCATException if the domain was used after the main device was closed or deactivated
   */
  public DomainState state() {
    checkValid();
    int[] out = new int[3];
    int ret = EtherCATJNI.domainState(handle, out);
    EtherCATMainDevice.check(ret, "ecrt_domain_state");
    return new DomainState(out[0], out[1], out[2] != 0);
  }

  long handle() {
    return handle;
  }

  private void checkValid() {
    if (invalid || mainDevice.isClosed()) {
      throw new EtherCATException(
          "EtherCATDomain used after the main device was closed or deactivated — the domain handle and its process data"
              + " are no longer valid");
    }
  }
}
