package dev.agentropolis.worldq.xr

// Local state only. No camera, renderer, network or Android permission APIs.
// Local follow-up to research/worldq-xr-p0 @ ec77d1a69402cfb070e6fa4578964f0998a5f884
// Base main SHA: 64b760bbdae744a24f4410338a32e92e2387f528
//
// normalizeYaw maps a finite angle into [0, 360) with +0.0 (never 360.0, never -0.0)
// so Pose data-class equality stays consistent for replay.
data class Pose(val x: Double, val y: Double, val z: Double,
                val scale: Double = 1.0, val yaw: Double = 0.0)
enum class Session { STOPPED, DENIED, UNSUPPORTED, TRACKING, LOST }
class SpatialState {
    var session = Session.STOPPED
        private set
    var pose: Pose? = null
        private set
    var selected = false
        private set
    val asset = "UNVERIFIED_PLACEHOLDER"
    fun start(supported: Boolean, permission: Boolean) {
        reset()
        session = if (!supported) Session.UNSUPPORTED else if (!permission) Session.DENIED else Session.TRACKING
    }
    fun trackingLost() {
        if (session == Session.TRACKING) {
            session = Session.LOST
            selected = false
        }
    }
    fun trackingRecovered() {
        if (session == Session.LOST) session = Session.TRACKING
    }
    fun place(x: Double, y: Double, z: Double, planeHit: Boolean): Boolean {
        if (session != Session.TRACKING || !planeHit || !listOf(x,y,z).all { it.isFinite() }) return false
        pose = Pose(x,y,z)
        selected = true
        return true
    }
    fun select(hit: Boolean) {
        selected = session == Session.TRACKING && pose != null && hit
    }
    fun transform(dx: Double, dz: Double, factor: Double, twist: Double): Boolean {
        val p = pose ?: return false
        if (session != Session.TRACKING || !selected || factor <= 0 || !listOf(dx,dz,factor,twist).all { it.isFinite() }) return false
        val x = p.x + dx
        val z = p.z + dz
        val yaw = normalizeYaw(p.yaw + twist)
        if (!listOf(x,z,yaw).all { it.isFinite() }) return false
        pose = p.copy(x=x,z=z,scale=(p.scale*factor).coerceIn(0.25,4.0),yaw=yaw)
        return true
    }
    fun reset() { pose = null; selected = false; session = Session.STOPPED }
    companion object {
        /**
         * Maps a finite yaw in degrees into `[0, 360)` with `+0.0`
         * (never `360.0`, never `-0.0`) so [Pose] data-class equality
         * stays consistent for replay.
         *
         * Non-finite input is rejected with [IllegalArgumentException],
         * matching the reject policy of [SpatialState.transform] (which
         * returns `false` for non-finite deltas instead of throwing).
         *
         * Huge finite values are accepted and normalized as-is.
         *
         * Draft decision from GrokFleet (NEURO has not confirmed):
         * "angular precision degrades above roughly 1e15 degrees, because
         * ulp(1e15) is 0.125 and so at 1e15 the input carries no
         * sub-degree information."
         *
         * Wording check: `ulp(1e15) = 0.125` is accurate (float64,
         * 1e15 is in `[2^49, 2^50)`). The clause "no sub-degree
         * information" is not accurate: 0.125 deg is still sub-degree
         * (eighths of a degree). All sub-degree information is lost
         * only when `ulp >= 1` deg, which starts at `2^52`
         * (`4503599627370496.0`, about `4.503599627370496e15`).
         *
         * @throws IllegalArgumentException if [yawDegrees] is NaN or infinite.
         */
        fun normalizeYaw(yawDegrees: Double): Double {
            require(yawDegrees.isFinite())
            val m = yawDegrees % 360.0
            val r = if (m < 0) m + 360.0 else m
            return if (r >= 360.0) 0.0 else r + 0.0
        }
    }
}
