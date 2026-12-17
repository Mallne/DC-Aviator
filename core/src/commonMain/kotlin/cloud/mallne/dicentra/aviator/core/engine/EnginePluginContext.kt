package cloud.mallne.dicentra.aviator.core.engine

import cloud.mallne.dicentra.aviator.model.ServiceLocator
import cloud.mallne.dicentra.aviator.core.execution.logging.AviatorLogger
import kotlin.uuid.Uuid

/** Definition-scoped execution data exposed to engine plugins. */
data class EnginePluginContext<out I : Any>(
    val locator: ServiceLocator,
    val definition: ExecutableDefinition,
    val input: I,
) {
    internal var logger: AviatorLogger? = null
    internal var isLoggingSuppressed: (String) -> Boolean = { false }

    /** Log through the engine's host logger, respecting installed-plugin suppression tags. */
    fun log(id: String = Uuid.random().toString(), loggerScope: AviatorLogger.() -> Unit) {
        if (!isLoggingSuppressed(id)) logger?.loggerScope()
    }
}
