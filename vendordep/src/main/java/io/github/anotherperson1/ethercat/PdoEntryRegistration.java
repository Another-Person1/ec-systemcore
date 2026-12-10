package io.github.anotherperson1.ethercat;

/**
 * Result of registering a PDO entry into a domain with
 * {@link SubDeviceConfig#registerPdoEntryDetailed(int, int, EtherCATDomain)}.
 *
 * @param offset byte offset of the entry within the domain's process data (the return value of
 *     {@code ecrt_slave_config_reg_pdo_entry})
 * @param bitPosition bit position within the byte at {@code offset}, for bit-level entries (the C out-parameter)
 */
public record PdoEntryRegistration(int offset, int bitPosition) {}
