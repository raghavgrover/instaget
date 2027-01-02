package com.instaget.downloader.analytics

import com.google.android.ump.ConsentInformation.ConsentStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaInstallsTest {

    private val allPurposes = "11111111111"

    private fun allowed(status: Int, additional: String?, purposes: String?) =
        MetaInstalls.isAllowed(status, additional, purposes)

    @Test
    fun `allowed where no consent is required`() {
        assertTrue(allowed(ConsentStatus.NOT_REQUIRED, null, null))
    }

    @Test
    fun `not allowed while consent is unknown or still required`() {
        assertFalse(allowed(ConsentStatus.UNKNOWN, "2~89~dv.", allPurposes))
        assertFalse(allowed(ConsentStatus.REQUIRED, "2~89~dv.", allPurposes))
    }

    @Test
    fun `allowed when the user agreed to Meta and every purpose`() {
        assertTrue(allowed(ConsentStatus.OBTAINED, "2~43.89.101~dv.300", allPurposes))
        assertTrue(allowed(ConsentStatus.OBTAINED, "1~89", "1011001"))
    }

    @Test
    fun `not allowed when Meta was refused or only disclosed`() {
        assertFalse(allowed(ConsentStatus.OBTAINED, "2~43.101~dv.89", allPurposes))
        assertFalse(allowed(ConsentStatus.OBTAINED, "2~~dv.89", allPurposes))
        assertFalse(allowed(ConsentStatus.OBTAINED, "2~890.189~dv.", allPurposes))
        assertFalse(allowed(ConsentStatus.OBTAINED, null, allPurposes))
    }

    @Test
    fun `without an answer from Google only devices clearly outside Europe count`() {
        assertTrue(MetaInstalls.isOutsideConsentRegion("Asia/Kolkata", "in", "in"))
        assertTrue(MetaInstalls.isOutsideConsentRegion("America/Sao_Paulo", "", null))
        assertFalse(MetaInstalls.isOutsideConsentRegion("Europe/London", "in", "in"))
        assertFalse(MetaInstalls.isOutsideConsentRegion("Atlantic/Canary", "", ""))
        assertFalse(MetaInstalls.isOutsideConsentRegion("Asia/Kolkata", "gb", "in"))
        assertFalse(MetaInstalls.isOutsideConsentRegion("Asia/Kolkata", "", "DE"))
        assertFalse("no usable time zone", MetaInstalls.isOutsideConsentRegion("GMT", "", ""))
    }

    @Test
    fun `not allowed when a needed purpose was refused`() {
        for (purpose in listOf(1, 3, 4, 7)) {
            val refused = allPurposes.replaceRange(purpose - 1, purpose, "0")
            assertFalse("purpose $purpose", allowed(ConsentStatus.OBTAINED, "2~89~dv.", refused))
        }
        assertFalse(allowed(ConsentStatus.OBTAINED, "2~89~dv.", ""))
        assertFalse(allowed(ConsentStatus.OBTAINED, "2~89~dv.", null))
    }
}
