package dev.orbithash.worker.infrastructure.config

import dev.orbithash.kernel.time.SystemTimeSource
import dev.orbithash.kernel.time.TimeSource
import dev.orbithash.worker.application.ChaosSettings
import dev.orbithash.worker.application.ComputeForcesUseCase
import dev.orbithash.worker.infrastructure.grpc.ForceCalculatorGrpcService
import dev.orbithash.worker.infrastructure.runtime.HaltingProcessTerminator
import dev.orbithash.worker.infrastructure.runtime.ProcessTerminator
import dev.orbithash.worker.infrastructure.runtime.WorkerIdentity
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** Montagem do worker: identidade, casos de uso e servidor gRPC. */
@Configuration
@EnableConfigurationProperties(WorkerProperties::class)
internal class WorkerConfig {
    @Bean
    fun timeSource(): TimeSource = SystemTimeSource

    @Bean
    fun chaosSettings() = ChaosSettings()

    @Bean
    fun computeForcesUseCase(
        chaos: ChaosSettings,
        time: TimeSource,
    ) = ComputeForcesUseCase(chaos, time)

    @Bean
    fun workerIdentity(
        properties: WorkerProperties,
        @Value("\${spring.grpc.server.port}") port: Int,
    ): WorkerIdentity = WorkerIdentity.detect(properties.advertisedHost, port)

    @Bean
    fun processTerminator(): ProcessTerminator = HaltingProcessTerminator()

    @Bean
    fun forceCalculatorGrpcService(
        computeForces: ComputeForcesUseCase,
        chaos: ChaosSettings,
        identity: WorkerIdentity,
        terminator: ProcessTerminator,
    ) = ForceCalculatorGrpcService(computeForces, chaos, identity, terminator)
}
