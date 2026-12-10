package io.github.anotherperson1.ethercat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Pure-Java tests for the parts of the API that do not require the native driver or a Systemcore. The native layer
 * itself can only be exercised on a Systemcore with the ethercat-igh .ipk installed.
 */
class EtherCATApiTest {
  @Test
  void directionMatchesEcDirectionEnum() {
    // ec_direction_t: EC_DIR_INVALID=0, EC_DIR_OUTPUT=1, EC_DIR_INPUT=2
    assertEquals(2, Direction.INPUT.nativeValue());
    assertEquals(1, Direction.OUTPUT.nativeValue());
  }

  @Test
  void watchdogModeMatchesEcWatchdogModeEnum() {
    // ec_watchdog_mode_t: EC_WD_DEFAULT=0, EC_WD_ENABLE=1, EC_WD_DISABLE=2
    assertEquals(0, WatchdogMode.DEFAULT.nativeValue());
    assertEquals(1, WatchdogMode.ENABLE.nativeValue());
    assertEquals(2, WatchdogMode.DISABLE.nativeValue());
  }

  @Test
  void mainDeviceStateDecodesAlStateBits() {
    MainDeviceState state = new MainDeviceState(3, MainDeviceState.AL_PREOP | MainDeviceState.AL_SAFEOP, true);
    assertEquals(3, state.subDevicesResponding());
    assertEquals(0b110, state.alStates());
    assertTrue(state.linkUp());
    assertTrue(!state.isOperational());
    assertTrue(new MainDeviceState(1, MainDeviceState.AL_OP, false).isOperational());
  }

  @Test
  void domainStateConstantsMatchEcWcState() {
    assertEquals(0, DomainState.WC_ZERO);
    assertEquals(1, DomainState.WC_INCOMPLETE);
    assertEquals(2, DomainState.WC_COMPLETE);
    DomainState state = new DomainState(7, DomainState.WC_COMPLETE, false);
    assertEquals(7, state.workingCounter());
    assertTrue(!state.redundancyActive());
  }

  @Test
  void subDeviceConfigStateConstantsMatchAlStates() {
    assertEquals(1, SubDeviceConfigState.AL_INIT);
    assertEquals(2, SubDeviceConfigState.AL_PREOP);
    assertEquals(4, SubDeviceConfigState.AL_SAFEOP);
    assertEquals(8, SubDeviceConfigState.AL_OP);
  }

  @Test
  void exceptionIsRuntimeException() {
    assertTrue(RuntimeException.class.isAssignableFrom(EtherCATException.class));
  }
}
