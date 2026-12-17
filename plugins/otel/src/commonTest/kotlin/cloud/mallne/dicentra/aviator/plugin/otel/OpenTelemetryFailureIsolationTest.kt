package cloud.mallne.dicentra.aviator.plugin.otel

import kotlinx.coroutines.CancellationException
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class OpenTelemetryFailureIsolationTest {
    @Test
    fun telemetryFailureDoesNotFailTheOperation() {
        assertFalse(safelyRunTelemetry(onFailure = {}) {
            throw IllegalStateException("telemetry failed")
        })
    }

    @Test
    fun successfulTelemetryActionRemainsEnabled() {
        assertTrue(safelyRunTelemetry(onFailure = {}) {})
    }

    @Test
    fun cancellationIsNotSwallowed() {
        assertFailsWith<CancellationException> {
            safelyRunTelemetry(onFailure = {}) { throw CancellationException("cancelled") }
        }
    }

    @Test
    fun telemetryFailureIsReportedWithoutEscaping() {
        val failure = IllegalStateException("telemetry failed")
        var reported: Throwable? = null
        assertFalse(safelyRunTelemetry(onFailure = { reported = it }) { throw failure })
        assertSame(failure, reported)
    }

    @Test
    fun failureInReporterIsAlsoIsolated() {
        assertFalse(safelyRunTelemetry(onFailure = { error("logger failed") }) {
            error("telemetry failed")
        })
    }
}
