package com.example.journey

import org.junit.Assert.*
import org.junit.Test

class ArrivalDetectorTest {
    @Test fun passingTheEntranceOrLosingTheSignalDoesNotConfirmArrival() {
        val detector = ArrivalDetector()
        assertFalse(detector.confirmed(true, 1000))
        assertFalse(detector.confirmed(false, 15000))
        assertFalse(detector.confirmed(true, 30000))
        assertFalse(detector.confirmed(true, 120000))
        assertFalse(detector.confirmed(true, 150000))
        assertTrue(detector.confirmed(true, 180000))
    }
}
