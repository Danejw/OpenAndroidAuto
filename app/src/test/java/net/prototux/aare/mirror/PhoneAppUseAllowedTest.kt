package net.prototux.aare.mirror

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneAppUseAllowedTest {
    @Test fun requiresActualSafeLiveVehicleState() {
        assertTrue(phoneAppUseAllowed(true, true, false, false, false, false))
        assertFalse(phoneAppUseAllowed(false, true, false, false, false, false))
        assertFalse(phoneAppUseAllowed(true, false, false, false, false, false))
        assertFalse(phoneAppUseAllowed(true, true, true, false, false, false))
        assertFalse(phoneAppUseAllowed(true, true, false, true, false, false))
        assertFalse(phoneAppUseAllowed(true, true, false, false, true, false))
        assertFalse(phoneAppUseAllowed(true, true, false, false, false, true))
    }
}
