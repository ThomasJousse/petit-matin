package com.petitmatin.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun parsesStandardAndPrefixedVersions() {
        assertEquals(SemanticVersion(1, 2, 3), SemanticVersion.parse("v1.2.3"))
        assertEquals(SemanticVersion(1, 2, 0), SemanticVersion.parse("1.2"))
        assertEquals(SemanticVersion(2, 0, 0), SemanticVersion.parse("v2"))
        assertNull(SemanticVersion.parse("invalid"))
    }

    @Test
    fun detectsNewerVersionsCorrectly() {
        assertTrue(VersionComparator.isNewerVersion("v1.1.0", "1.0.1"))
        assertTrue(VersionComparator.isNewerVersion("v1.0.2", "1.0.1"))
        assertTrue(VersionComparator.isNewerVersion("v2.0.0", "1.9.9"))
        assertFalse(VersionComparator.isNewerVersion("v1.1.0", "1.1.0"))
        assertFalse(VersionComparator.isNewerVersion("v1.0.0", "1.1.0"))
        assertFalse(VersionComparator.isNewerVersion("bad-tag", "1.1.0"))
    }
}
