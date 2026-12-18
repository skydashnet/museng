package id.skydash.musevault.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PembandingVersiSemantikTest {
    @Test
    fun apakahLebihBaru_membandingkanTagDenganBenar() {
        assertTrue(PembandingVersiSemantik.apakahLebihBaru("v0.2.0", "0.1.0"))
        assertTrue(PembandingVersiSemantik.apakahLebihBaru("1.0.0", "0.9.9"))
        assertTrue(PembandingVersiSemantik.apakahLebihBaru("0.1.1", "0.1.0-beta.1"))
        assertFalse(PembandingVersiSemantik.apakahLebihBaru("v0.1.0", "0.1.0"))
        assertFalse(PembandingVersiSemantik.apakahLebihBaru("0.1.0-rc.1", "0.1.0"))
        assertFalse(PembandingVersiSemantik.apakahLebihBaru("tidak-valid", "0.1.0"))
    }
}
