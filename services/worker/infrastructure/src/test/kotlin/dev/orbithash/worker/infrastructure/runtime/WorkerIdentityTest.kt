package dev.orbithash.worker.infrastructure.runtime

import java.net.InetAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class WorkerIdentityTest {
    @Test
    fun `deve usar o hostname e o IP da máquina quando nada é sobrescrito`() {
        val local = InetAddress.getLocalHost()

        val identidade = WorkerIdentity.detect(workerId = null, advertisedHost = " ", port = 9095)

        assertEquals("worker-${local.hostName}", identidade.workerId)
        assertEquals(local.hostAddress, identidade.advertisedHost)
        assertEquals(9095, identidade.port)
    }

    @Test
    fun `deve usar os valores informados e gerar incarnation nova quando sobrescritos`() {
        val primeira = WorkerIdentity.detect(workerId = "worker-a", advertisedHost = "localhost", port = 9096)
        val segunda = WorkerIdentity.detect(workerId = "worker-a", advertisedHost = "localhost", port = 9096)

        assertEquals("worker-a", primeira.workerId)
        assertEquals("localhost", primeira.advertisedHost)
        assertNotEquals(primeira.incarnation, segunda.incarnation)
    }
}
