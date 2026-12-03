package com.autobrama.app.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseVersionsTest {
    @Test fun upgradeWhenGitHubTagIsNewer() {
        assertTrue(ReleaseVersions.isNewer("v1.3.6", "1.3.5"))
        assertTrue(ReleaseVersions.isNewer("v1.4.0", "1.3.99"))
        assertTrue(ReleaseVersions.isNewer("v2.0.0", "1.99.99"))
    }
    @Test fun doNotDowngradeOrReinstallSameVersion() {
        assertFalse(ReleaseVersions.isNewer("v1.3.4", "1.3.5"))
        assertFalse(ReleaseVersions.isNewer("v1.3.5", "1.3.5"))
        assertFalse(ReleaseVersions.isNewer("1.3.5", "v1.3.5"))
    }
    @Test fun rejectUnstableOrUntrustedVersionStrings() {
        assertFalse(ReleaseVersions.isNewer("v1.4.0-rc1", "1.3.5"))
        assertFalse(ReleaseVersions.isNewer("../../bad", "1.3.5"))
    }
}
