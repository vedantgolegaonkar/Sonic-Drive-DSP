package com.herambh.cardsp

import com.herambh.cardsp.data.BuiltInProfiles
import com.herambh.cardsp.data.DspParameters
import com.herambh.cardsp.data.DspProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class DspProfileTest {

    @Test
    fun allTwentyFiveBuiltInProfilesExistWithTenBandsAndUniqueIds() {
        val names = BuiltInProfiles.ALL.map { it.name }
        assertEquals(
            listOf(
                "Flat",
                "Normal",
                "Bass Boost",
                "Deep Bass",
                "Dynamic Bass",
                "Vocal",
                "Clear Sound",
                "Podcast / Speech",
                "Rock",
                "Pop",
                "Classical",
                "Jazz",
                "Hip-Hop / Rap",
                "EDM / Electronic",
                "Dance",
                "R&B / Soul",
                "Acoustic",
                "Country",
                "Metal",
                "Highway",
                "Loudness",
                "Night Mode",
                "Surround / Wide",
                "Cinema / Movie",
                "Custom"
            ),
            names
        )
        assertEquals(BuiltInProfiles.ALL.size, BuiltInProfiles.ALL.map { it.id }.toSet().size)
        BuiltInProfiles.ALL.forEach { profile ->
            assertEquals(10, profile.parameters.eqBandsDb.size)
            assertEquals(profile.parameters.clamped(), profile.parameters)
        }
    }

    @Test
    fun parametersClampingEnforcesSafeBounds() {
        val extreme = DspParameters(
            inputGainDb = 99f,
            eqBandsDb = listOf(-40f, 30f),
            bassDb = 25f,
            outputGainDb = -50f,
            balanceLeftRight = 5f,
            limiterThresholdDb = 3f,
            limiterReleaseMs = 2f,
            mbcRatio = 50f
        ).clamped()

        assertEquals(12f, extreme.inputGainDb, 0.001f)
        assertEquals(10, extreme.eqBandsDb.size)
        assertEquals(-12f, extreme.eqBandsDb[0], 0.001f)
        assertEquals(12f, extreme.eqBandsDb[1], 0.001f)
        assertEquals(0f, extreme.eqBandsDb[2], 0.001f)
        assertEquals(12f, extreme.bassDb, 0.001f)
        assertEquals(-15f, extreme.outputGainDb, 0.001f)
        assertEquals(1f, extreme.balanceLeftRight, 0.001f)
        assertEquals(-0.1f, extreme.limiterThresholdDb, 0.001f)
        assertEquals(20f, extreme.limiterReleaseMs, 0.001f)
        assertEquals(8f, extreme.mbcRatio, 0.001f)
    }

    @Test
    fun profileJsonSerializationRoundTripsCleanly() {
        val original = DspProfile(
            id = "test_1",
            name = "Highway",
            description = "Test",
            isBuiltIn = false,
            parameters = BuiltInProfiles.BASS_BOOST.parameters.copy(
                mbcEnabled = true,
                mbcRatio = 3.2f,
                balanceLeftRight = -0.25f
            )
        )
        val parsed = DspProfile.fromJson(original.toJson())
        assertNotNull(parsed)
        assertEquals(original.id, parsed?.id)
        assertEquals(original.name, parsed?.name)
        assertEquals(original.parameters.mbcEnabled, parsed?.parameters?.mbcEnabled)
        assertEquals(3.2f, parsed?.parameters?.mbcRatio ?: 0f, 0.001f)
        assertEquals(-0.25f, parsed?.parameters?.balanceLeftRight ?: 0f, 0.001f)
        assertEquals(original.parameters.eqBandsDb, parsed?.parameters?.eqBandsDb)
    }
}
