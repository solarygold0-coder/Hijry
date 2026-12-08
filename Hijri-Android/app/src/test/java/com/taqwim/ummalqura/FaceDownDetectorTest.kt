package com.taqwim.ummalqura
import com.taqwim.ummalqura.appointments.FaceDownDetector
import org.junit.Assert.*
import org.junit.Test
class FaceDownDetectorTest {
    @Test fun deliberateFlipMutesOnceAfterStablePosition() {
        val d=FaceDownDetector()
        assertFalse(d.update(0f,0f,9.8f,0));assertFalse(d.update(0f,0f,-9.8f,100))
        assertFalse(d.update(0f,0f,-9.8f,699));assertTrue(d.update(0f,0f,-9.8f,700));assertFalse(d.update(0f,0f,-9.8f,900))
    }
    @Test fun alreadyFaceDownRequiresATurn() {
        val d=FaceDownDetector();assertFalse(d.update(0f,0f,-9.8f,0));assertFalse(d.update(0f,0f,-9.8f,1000))
    }
    @Test fun shakingAndVerticalPositionsDoNotTrigger() {
        val d=FaceDownDetector();d.update(0f,9.8f,0f,0)
        assertFalse(d.update(0f,0f,-20f,100));assertFalse(d.update(0f,0f,-20f,900));assertFalse(d.update(0f,9.8f,0f,2000))
    }
    @Test fun returningUprightResetsStabilityTimer() {
        val d=FaceDownDetector();d.update(0f,0f,9.8f,0);d.update(0f,0f,-9.8f,100);d.update(0f,0f,9.8f,500)
        assertFalse(d.update(0f,0f,-9.8f,1000));assertFalse(d.update(0f,0f,-9.8f,1500));assertTrue(d.update(0f,0f,-9.8f,1600))
    }
}
