package com.taqwim.ummalqura.appointments
import kotlin.math.abs
/** Require a deliberate turn and 600 ms of stable face-down posture. */
class FaceDownDetector {
    private var armed=false
    private var downSince: Long?=null
    private var triggered=false
    fun update(x: Float,y: Float,z: Float,millis: Long): Boolean {
        if(triggered) return false
        val magnitude=x*x+y*y+z*z
        if(magnitude !in 49f..144f) { downSince=null;return false }
        if(z > -3f) armed=true
        if(!armed || z>=-7f || abs(x)>=5f || abs(y)>=5f) {downSince=null;return false}
        val since=downSince ?: millis.also {downSince=it}
        if(millis-since<600) return false
        triggered=true
        return true
    }
}
