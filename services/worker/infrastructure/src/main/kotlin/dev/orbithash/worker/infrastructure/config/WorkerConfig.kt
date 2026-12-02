package dev.orbithash.worker.infrastructure.config

import dev.orbithash.contracts.v1.WorkerRegistryGrpcKt
import dev.orbithash.kernel.time.SystemTimeSource
import dev.orbithash.kernel.time.TimeSource
import dev.orbithash.worker.application.ChaosSettings
import dev.orbithash.worker.application.ComputeForcesUseCase
import dev.orbithash.worker.infrastructure.grpc.ForceCalculatorGrpcService
import dev.orbithash.worker.infrastructure.grpc.RegistrationClient
import dev.orbithash.worker.infrastructure.runtime.HaltingProcessTerminator
import dev.orbithash.worker.infrastructure.runtime.ProcessTerminator
import dev.orbithash.worker.infrastructure.runtime.RegistrationLoop
import dev.orbithash.worker.infrastructure.runtime.WorkerIdentity
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.grpc.client.GrpcChannelFactory

/** Montagem do worker: identidade, casos de uso, servidor gRPC e laço de registro no coordenador. */
@Configuration
@EnableConfigurationProperties(WorkerProperties::class)
internal class WorkerConfig {
    /** Relógio do sistema. */
    @Bean
    fun timeSource(): TimeSource = SystemTimeSource

    /** Falhas injetadas no worker. */
    @Bean
    fun chaosSettings() = ChaosSettings()

    /** Caso de uso do cálculo de forças. */
    @Bean
    fun computeForcesUseCase(
        chaos: ChaosSettings,
        time: TimeSource,
    ) = ComputeForcesUseCase(chaos, time)

    /** Identidade do worker no cluster. */
    @Bean
    fun workerIdentity(
        properties: WorkerProperties,
        @Value("\${spring.grpc.server.port}") port: Int,
    ): WorkerIdentity = WorkerIdentity.detect(properties.id, properties.advertisedHost, port)

    /** Encerramento abrupto do processo (queda injetada). */
    @Bean
    fun processTerminator(): ProcessTerminator = HaltingProcessTerminator()

    /** Servidor gRPC do cálculo de forças. */
    @Bean
    fun forceCalculatorGrpcService(
        computeForces: ComputeForcesUseCase,
        chaos: ChaosSettings,
        identity: WorkerIdentity,
        terminator: ProcessTerminator,
    ) = ForceCalculatorGrpcService(computeForces, chaos, identity, terminator)

    /** Cliente de registro e heartbeat no coordenador; excluído do cluster, o worker volta sem atraso. */
    @Bean
    fun registrationClient(
        channels: GrpcChannelFactory,
        identity: WorkerIdentity,
        chaos: ChaosSettings,
    ) = RegistrationClient(
        WorkerRegistryGrpcKt.WorkerRegistryCoroutineStub(channels.createChannel(COORDINATOR_CHANNEL)),
        identity,
        onDropped = chaos::reset,
    )

    /** Laço de pertencimento ao cluster. */
    @Bean
    fun registrationLoop(client: RegistrationClient) = RegistrationLoop(client)

    private companion object {
        /** Canal configurado em `spring.grpc.client.channel.coordinator`. */
        const val COORDINATOR_CHANNEL = "coordinator"
    }
}
