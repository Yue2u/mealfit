package com.mealfit.domain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelCatalogTest {

    private fun device(ramGb: Long, freeGb: Long) = DeviceSpecs(
        totalRamBytes = ramGb * 1_000_000_000,
        freeStorageBytes = freeGb * 1_000_000_000,
        abi = "arm64-v8a",
    )

    @Test
    fun `small phone gets the lite model`() {
        assertEquals(ModelTier.LITE, ModelCatalog.recommended(device(4, 32)).tier)
    }

    @Test
    fun `eight gigabyte phone gets the balanced model`() {
        assertEquals(ModelTier.BALANCED, ModelCatalog.recommended(device(8, 64)).tier)
    }

    @Test
    fun `twelve gigabyte phone gets the quality model`() {
        assertEquals(ModelTier.QUALITY, ModelCatalog.recommended(device(12, 128)).tier)
    }

    @Test
    fun `low storage does not downgrade the RAM tier`() {
        val device = device(12, 2)
        val recommended = ModelCatalog.recommended(device)

        assertEquals(ModelTier.QUALITY, recommended.tier)
        assertTrue(!recommended.fitsStorage(device.freeStorageBytes))
    }

    @Test
    fun `every model is unique and has a plausible size`() {
        assertEquals(ModelCatalog.all.size, ModelCatalog.all.map { it.id }.toSet().size)
        ModelCatalog.all.forEach { model ->
            assertTrue(model.sizeBytes > 100_000_000)
            assertTrue(model.url.startsWith("https://"))
            assertTrue(model.fileName.endsWith(".litertlm"))
            assertTrue(model.minRamBytes > 0)
        }
    }

    @Test
    fun `every model is pinned to a revision and a checksum`() {
        ModelCatalog.all.forEach { model ->
            assertEquals(40, model.revision.length)
            assertEquals(64, model.sha256.length)
            assertTrue(model.sha256.all { it in "0123456789abcdefABCDEF" })
            assertTrue(model.url.contains("/resolve/${model.revision}/"))
            assertTrue(model.url.endsWith(model.remoteFileName))
        }
    }

    @Test
    fun `bigger tiers need more memory`() {
        val sorted = ModelCatalog.all.sortedBy { it.tier.ordinal }
        assertEquals(sorted, sorted.sortedBy { it.minRamBytes })
    }
}
