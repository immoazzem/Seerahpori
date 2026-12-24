package dev.mh.seerahpori

import org.junit.Assert.*
import org.junit.Test

class StudentServiceRoutesTest {
    @Test fun exactAffiliateEntryIsReadOnlyAndAllApplicationPathsAreDenied() {
        val route=Site.ROOT+"/dashboard/affiliate"
        assertTrue(StudyRoutes.allowed(route))
        listOf(route+"/apply",route+"?ref=fixture",route+"#apply",route+"/status",route+"/payouts",
            "https://other.invalid/dashboard/affiliate").forEach { assertFalse(StudyRoutes.allowed(it)) }
    }
    @Test fun exactSessionAvailabilityEntryIsReadOnlyAndBookingPathsAreDenied() {
        val route=Site.ROOT+"/dashboard/sessions"
        assertTrue(StudyRoutes.allowed(route))
        listOf(route+"/book",route+"/fixture",route+"?slot=fixture",route+"#join",
            "https://other.invalid/dashboard/sessions",route.replace("https:","http:")).forEach { assertFalse(StudyRoutes.allowed(it)) }
    }
}
