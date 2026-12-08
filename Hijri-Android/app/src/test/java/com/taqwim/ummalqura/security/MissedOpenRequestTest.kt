package com.taqwim.ummalqura.security
import org.junit.Assert.*
import org.junit.Test
class MissedOpenRequestTest {
    @Test fun validLegacyAndUuidIdsArePreserved() {
        listOf("legacy-42","5ead7f93-47c1-4f92-98af-8689ecdcf096").forEach {
            assertEquals(MissedOpenRequest(it,0,1),MissedOpenRequest.parse(it,0,1))
        }
    }
    @Test fun malformedPrivateLaunchDataIsRejected() {
        listOf(null,"","  ","x".repeat(129),"bad\u0000id","bad\nid").forEach {
            assertNull(MissedOpenRequest.parse(it,1,1))
        }
        assertNull(MissedOpenRequest.parse("valid",-1,1))
        assertNull(MissedOpenRequest.parse("valid",1,0))
        assertNull(MissedOpenRequest.parse("valid",1,-1))
    }
}
