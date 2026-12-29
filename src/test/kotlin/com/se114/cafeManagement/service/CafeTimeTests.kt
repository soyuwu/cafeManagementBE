package com.se114.cafeManagement.service

import java.time.Instant
import java.time.LocalDate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CafeTimeTests {
    @Test
    fun businessDateUsesVietnamMidnightBoundary() {
        assertEquals(
            LocalDate.parse("2026-12-31"),
            Instant.parse("2026-12-31T16:59:59Z").atZone(CafeTime.businessZone).toLocalDate()
        )
        assertEquals(
            LocalDate.parse("2027-01-01"),
            Instant.parse("2026-12-31T17:00:00Z").atZone(CafeTime.businessZone).toLocalDate()
        )
    }
}
