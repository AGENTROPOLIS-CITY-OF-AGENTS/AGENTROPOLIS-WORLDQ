package dev.agentropolis.worldq.xr

// Runnable Kotlin checks for the SpatialState yaw-normalization patch.
// Local triage folder (from /workspace/p0-triage-2026-12-01/WORLDQ-5):
//   kotlinc patch/SpatialState.kt tests/SpatialStateTest.kt -include-runtime -d kotlin-run/xr-tests.jar
//   java -jar kotlin-run/xr-tests.jar
// After applying patch/SpatialState.kt.diff to PR #6 head ec77d1a, the same files live at
// research/xr-p0/SpatialState.kt and research/xr-p0/SpatialStateTest.kt, plus a root
// .gitignore that ignores kotlin-run/. Command from a checkout of that tree:
//   kotlinc research/xr-p0/SpatialState.kt research/xr-p0/SpatialStateTest.kt -include-runtime -d kotlin-run/xr-tests.jar
//   java -jar kotlin-run/xr-tests.jar
// Sr. Engineer JVM run (rereview-0845) used the local triage paths with Temurin 17.0.21.1
// and kotlinc 2.0.21. AXI54 did not run kotlinc in this pass. Do not install a toolchain here.

fun isPlusZero(x: Double): Boolean = x == 0.0 && 1.0 / x > 0.0

fun expectIllegalArgument(block: () -> Unit) {
    var thrown = false
    try {
        block()
    } catch (e: IllegalArgumentException) {
        thrown = true
    }
    check(thrown) { "expected IllegalArgumentException" }
}

fun sessionChecks() {
    val s = SpatialState()
    s.start(true, false); check(!s.place(0.0, 0.0, 0.0, true))
    s.start(false, true); check(s.session == Session.UNSUPPORTED)
    s.start(true, true); check(!s.place(0.0, 0.0, 0.0, false))
    check(s.place(0.0, 0.0, 0.0, true))
    check(s.transform(1.0, 2.0, 10.0, 90.0)); check(s.pose == Pose(1.0, 0.0, 2.0, 4.0, 90.0))
    s.select(false); check(!s.transform(1.0, 0.0, 1.0, 0.0))
    s.select(true); check(!s.transform(Double.NaN, 0.0, 1.0, 0.0))
    s.trackingLost(); check(!s.transform(1.0, 0.0, 1.0, 0.0))
    s.trackingRecovered(); check(!s.selected)
    s.reset(); check(s.pose == null && s.session == Session.STOPPED)
    s.start(true, true); check(s.place(0.0, 0.0, 0.0, true))
    check(s.transform(0.0, 0.0, 1.0, -90.0)); check(s.pose == Pose(0.0, 0.0, 0.0, 1.0, 270.0))
    check(!s.transform(0.0, 0.0, 1.0, Double.POSITIVE_INFINITY))
    s.trackingLost(); s.trackingRecovered(); check(!s.selected); check(!s.transform(1.0, 0.0, 1.0, 0.0))
    check(s.place(1.0, 0.0, 1.0, true) && s.selected)
}

fun regressionChecks() {
    val tiny = SpatialState.normalizeYaw(-1e-14)
    check(tiny == 0.0 && isPlusZero(tiny) && tiny != 360.0)
    val n360 = SpatialState.normalizeYaw(-360.0)
    check(isPlusZero(n360))
    val s = SpatialState()
    s.start(true, true)
    check(s.place(0.0, 0.0, 0.0, true))
    check(s.transform(0.0, 0.0, 1.0, -360.0))
    check(s.pose == Pose(0.0, 0.0, 0.0, 1.0, 0.0))
    check(s.pose != null && isPlusZero(s.pose!!.yaw))
    check(isPlusZero(SpatialState.normalizeYaw(720.0)))
    // Named-parameter use of yawDegrees (review note: the name was not previously asserted)
    check(SpatialState.normalizeYaw(yawDegrees = -90.0) == 270.0)
    check(isPlusZero(SpatialState.normalizeYaw(-0.0)))
    val near = SpatialState.normalizeYaw(359.9999999999999)
    check(near >= 0.0 && near < 360.0)
    // Huge finite values are accepted and normalized as-is.
    val large = SpatialState.normalizeYaw(1e17)
    check(large >= 0.0 && large < 360.0 && (large != 0.0 || isPlusZero(large)))
    expectIllegalArgument { SpatialState.normalizeYaw(Double.NaN) }
    expectIllegalArgument { SpatialState.normalizeYaw(Double.POSITIVE_INFINITY) }
    expectIllegalArgument { SpatialState.normalizeYaw(Double.NEGATIVE_INFINITY) }
}

fun main() {
    sessionChecks()
    regressionChecks()
    println("WORLDQ XR synthetic state checks passed")
}
