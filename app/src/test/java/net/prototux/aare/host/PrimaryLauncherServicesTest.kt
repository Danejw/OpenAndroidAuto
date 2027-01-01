package net.prototux.aare.host

import org.junit.Assert.assertEquals
import org.junit.Test

class PrimaryLauncherServicesTest {
    private data class Service(val pkg: String, val name: String, val nav: Boolean = false)

    private fun entries(vararg services: Service) =
        primaryLauncherServices(services.toList(), { it.pkg }, { it.nav }, { it.name })

    @Test
    fun hidesHostAndChoosesOneStableEntryPerPackage() {
        val a = Service("example.app", "A")
        val z = Service("example.app", "Z")
        val host = Service("com.google.android.projection.gearhead", "Host")
        val other = Service("example.other", "B")
        assertEquals(listOf(a, other), entries(z, host, other, a))
        assertEquals(entries(z, a, other), entries(other, a, z))
    }

    @Test
    fun navigationServiceTakesPriorityOverGenericService() {
        val nav = Service("example.app", "Z", true)
        assertEquals(listOf(nav), entries(Service("example.app", "A"), nav))
    }
}
