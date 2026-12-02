package dev.orbithash.worker.application

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RegistrationPolicyTest {
    private val politica = RegistrationPolicy()

    @Test
    fun `deve registrar imediatamente quando o worker acaba de subir`() {
        val passo = politica.next()

        assertEquals(RegistrationStep(RegistrationAction.REGISTER, 0), passo)
    }

    @Test
    fun `deve esperar cada vez mais até 5 segundos quando o registro falha seguidamente`() {
        val esperas =
            List(7) {
                politica.onFailure()
                politica.next().delayMillis
            }

        assertEquals(listOf(500L, 1_000L, 2_000L, 4_000L, 5_000L, 5_000L, 5_000L), esperas)
    }

    @Test
    fun `deve enviar heartbeats no intervalo do coordenador quando está registrado`() {
        politica.onFailure()

        politica.onRegistered(heartbeatIntervalMillis = 750)

        assertTrue(politica.isRegistered)
        assertEquals(RegistrationStep(RegistrationAction.HEARTBEAT, 750), politica.next())
    }

    @Test
    fun `deve registrar de novo imediatamente quando o heartbeat responde desconhecido`() {
        politica.onRegistered(1_000)

        val excluido = politica.onHeartbeat(known = false)

        assertTrue(excluido)
        assertFalse(politica.isRegistered)
        assertEquals(RegistrationStep(RegistrationAction.REGISTER, 0), politica.next())
    }

    @Test
    fun `deve continuar enviando heartbeats no mesmo intervalo quando o coordenador está fora do ar`() {
        politica.onRegistered(1_000)

        politica.onFailure()
        politica.onHeartbeat(known = true)

        assertEquals(RegistrationStep(RegistrationAction.HEARTBEAT, 1_000), politica.next())
    }

    @Test
    fun `deve manter o intervalo anterior quando o coordenador informa um intervalo inválido`() {
        politica.onRegistered(heartbeatIntervalMillis = 0)

        assertEquals(RegistrationPolicy.DEFAULT_HEARTBEAT_INTERVAL_MILLIS, politica.next().delayMillis)
    }
}
