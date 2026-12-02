package dev.orbithash.build

import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.getByType

/** Catálogo de versões `libs` acessível dentro dos convention plugins. */
internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

/** Busca uma biblioteca do catálogo pelo alias, falhando com mensagem clara se não existir. */
internal fun VersionCatalog.lib(alias: String): Provider<MinimalExternalModuleDependency> =
    findLibrary(alias).orElseThrow { IllegalStateException("Biblioteca '$alias' ausente em libs.versions.toml") }

/** Busca uma versão do catálogo pelo alias. */
internal fun VersionCatalog.version(alias: String): String =
    findVersion(alias).orElseThrow { IllegalStateException("Versão '$alias' ausente em libs.versions.toml") }.requiredVersion

/** Notação `grupo:nome:versão` de uma biblioteca, usada para artefatos do protoc. */
internal fun VersionCatalog.artifact(alias: String): String =
    lib(alias).get().let { "${it.module.group}:${it.module.name}:${it.versionConstraint.requiredVersion}" }
