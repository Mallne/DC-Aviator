package cloud.mallne.dicentra.aviator.plugin.otel

import kotlin.test.Test
import kotlin.test.assertFalse

class OpenTelemetryLinkageFailureTest {
    @Test
    fun missingTelemetryMethodDoesNotEscape() {
        assertFalse(safelyRunTelemetry(onFailure = {}) { throw NoSuchMethodError("incompatible OpenTelemetry API") })
    }
}
