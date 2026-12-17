package cloud.mallne.dicentra.aviator.plugin.otel

import cloud.mallne.dicentra.aviator.core.plugins.AviatorJsExport
import cloud.mallne.dicentra.aviator.core.execution.AviatorExecutionContext
import cloud.mallne.dicentra.aviator.core.plugins.PluginStagedExecutor
import cloud.mallne.dicentra.aviator.core.plugins.UniformAviatorPlugin
import io.opentelemetry.kotlin.ExperimentalApi
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable

@OptIn(ExperimentalApi::class)
@AviatorJsExport
object OpenTelemetryPlugin : UniformAviatorPlugin<OpenTelemetryPluginConfig> {
    override val identity: String = "DC-AV-OpenTelemetry"

    override fun install(config: OpenTelemetryPluginConfig.() -> Unit): OpenTelemetryPluginInstance {
        val pluginConfig = OpenTelemetryPluginConfig()
        config.invoke(pluginConfig)
        requireNotNull(pluginConfig.openTelemetry) {
            "OpenTelemetry instance must be configured via OpenTelemetryPluginConfig.openTelemetry"
        }
        return OpenTelemetryPluginInstance(
            configurationBundle = pluginConfig,
            x = FailureIsolatedOpenTelemetryExecutor(OpenTelemetryPluginExecutor(pluginConfig)),
        )
    }
}

/**
 * Tracing is best-effort: a broken or binary-incompatible telemetry SDK must not fail Aviator
 * requests. Cancellation remains part of request control flow and is never swallowed.
 */
private class FailureIsolatedOpenTelemetryExecutor(
    private val delegate: PluginStagedExecutor<
        AviatorExecutionContext<@Serializable Any, @Serializable Any>,
        @Serializable Any,
        @Serializable Any,
    >,
) : PluginStagedExecutor<
    AviatorExecutionContext<@Serializable Any, @Serializable Any>,
    @Serializable Any,
    @Serializable Any,
> by delegate {
    private var disabled = false

    override suspend fun beforeRequesting(context: AviatorExecutionContext<@Serializable Any, @Serializable Any>) =
        safely(context) { delegate.beforeRequesting(context) }

    override suspend fun afterRequesting(context: AviatorExecutionContext<@Serializable Any, @Serializable Any>) =
        safely(context) { delegate.afterRequesting(context) }

    override suspend fun afterPaintingResponse(context: AviatorExecutionContext<@Serializable Any, @Serializable Any>) =
        safely(context) { delegate.afterPaintingResponse(context) }

    override suspend fun afterFinished(context: AviatorExecutionContext<@Serializable Any, @Serializable Any>) =
        safely(context) { delegate.afterFinished(context) }

    private suspend inline fun safely(
        context: AviatorExecutionContext<@Serializable Any, @Serializable Any>,
        block: () -> Unit,
    ) {
        if (disabled) return
        if (!safelyRunTelemetry(onFailure = { failure ->
            try {
                context.log("otel") { warn("OpenTelemetry failed; request tracing disabled", failure) }
            } catch (_: Throwable) {
                // A failing logger must not disrupt the request.
            }
        }, block = block)) disabled = true
    }
}

internal inline fun safelyRunTelemetry(
    onFailure: (Throwable) -> Unit,
    block: () -> Unit,
): Boolean {
    try {
        block()
        return true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Throwable) {
        // Isolate telemetry failures, including JVM linkage errors.
        try {
            onFailure(failure)
        } catch (_: Throwable) {
            // A failing logger must not disrupt the request either.
        }
    }
    return false
}
