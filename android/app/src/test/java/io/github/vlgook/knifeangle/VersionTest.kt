package io.github.vlgook.knifeangle

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    @Test fun compare() {
        assertTrue(isNewer("v1.0.1", "1.0.0"))
        assertTrue(isNewer("1.10.0", "1.9.2"))
        assertTrue(isNewer("v2", "1.9.9"))
        assertFalse(isNewer("v1.0.0", "1.0.0"))
        assertFalse(isNewer("1.0", "1.0.0"))
        assertFalse(isNewer("v1.0.0", "1.1.0"))
        assertFalse(isNewer("nightly", "1.0.0"))
        assertFalse(isNewer("", "1.0.0"))
    }
}
