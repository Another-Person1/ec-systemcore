package io.github.anotherperson1.ethercat;

/**
 * Snapshot of {@code ec_domain_state_t}, returned by {@link EtherCATDomain#state()}.
 *
 * @param workingCounter value of the last working counter
 * @param wcState working counter interpretation ({@code ec_wc_state_t}: 0 = EC_WC_ZERO, 1 = EC_WC_INCOMPLETE,
 *     2 = EC_WC_COMPLETE)
 * @param redundancyActive true if a redundant link is in use
 */
public record DomainState(int workingCounter, int wcState, boolean redundancyActive) {
  /** {@code EC_WC_ZERO}: no registered process data were exchanged. */
  public static final int WC_ZERO = 0;
  /** {@code EC_WC_INCOMPLETE}: some of the registered process data were exchanged. */
  public static final int WC_INCOMPLETE = 1;
  /** {@code EC_WC_COMPLETE}: all registered process data were exchanged. */
  public static final int WC_COMPLETE = 2;
}
