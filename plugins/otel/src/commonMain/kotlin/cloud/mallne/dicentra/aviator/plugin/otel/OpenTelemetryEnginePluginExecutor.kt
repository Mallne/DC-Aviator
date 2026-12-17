package cloud.mallne.dicentra.aviator.plugin.otel

import cloud.mallne.dicentra.aviator.core.engine.EnginePluginContext
import io.opentelemetry.kotlin.ExperimentalApi
import io.opentelemetry.kotlin.tracing.SpanKind
import io.opentelemetry.kotlin.tracing.StatusData
import kotlin.coroutines.cancellation.CancellationException

@OptIn(ExperimentalApi::class)
internal class OpenTelemetryEnginePluginExecutor(
    private val config: OpenTelemetryPluginConfig,
) {
    private val tracer by lazy {
        config.openTelemetry!!.tracerProvider.getTracer("io.opentelemetry.aviator.engine", "1.0.0")
    }

    suspend fun <I : Any, O : Any> execute(
        context: EnginePluginContext<I>,
        proceed: suspend () -> Result<O>,
    ): Result<O> {
        val reportFailure: (Throwable) -> Unit = { failure ->
            try {
                context.log("otel") { warn("OpenTelemetry engine instrumentation failed", failure) }
            } catch (_: Throwable) {
                // A failing logger must not disrupt engine execution.
            }
        }
        val span = try {
            tracer.startSpan(
                name = "${context.definition.delegation} ${context.locator}",
                spanKind = SpanKind.INTERNAL,
            ) {
                setStringAttribute("aviator.service", context.locator.toString())
                setStringAttribute("aviator.template", context.definition.delegation)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Throwable) {
            reportFailure(failure)
            return proceed()
        }
        return try {
            val result = proceed()
            safelyRunTelemetry(reportFailure) {
                val failure = result.exceptionOrNull()
                if (failure == null) {
                    span.setStatus(StatusData.Ok)
                } else {
                    span.setStringAttribute("aviator.outcome", "failed")
                    span.setStringAttribute("error.type", failure::class.simpleName ?: "Exception")
                    span.setStatus(StatusData.Error("Engine invocation failed"))
                }
            }
            result
        } catch (cancelled: CancellationException) {
            safelyRunTelemetry(reportFailure) { span.setStringAttribute("aviator.outcome", "cancelled") }
            throw cancelled
        } catch (failure: Throwable) {
            safelyRunTelemetry(reportFailure) {
                span.setStringAttribute("aviator.outcome", "failed")
                span.setStringAttribute("error.type", failure::class.simpleName ?: "Throwable")
                span.setStatus(StatusData.Error("Engine invocation failed"))
            }
            throw failure
        } finally {
            safelyRunTelemetry(reportFailure) { span.end() }
        }
    }
}
