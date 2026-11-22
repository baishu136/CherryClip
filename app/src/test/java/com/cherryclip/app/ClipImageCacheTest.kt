package com.cherryclip.app

import com.cherryclip.app.data.ClipImageCache
import org.junit.Assert.assertEquals
import org.junit.Test

class ClipImageCacheTest {
    @Test
    fun sampleSizeStaysOneWhenImageSmallerThanTarget() {
        assertEquals(1, ClipImageCache.calculateInSampleSize(400, 300, 720, 300))
    }

    @Test
    fun sampleSizeUsesPowerOfTwoForLargeImages() {
        // 4000x3000 -> sample=4 => 1000x750 (>= 720x300); sample=8 => 500x375 (< 720)
        assertEquals(4, ClipImageCache.calculateInSampleSize(4000, 3000, 720, 300))
        // 4000x3000 -> sample=8 => 500x375 (>= 360x150); sample=16 => 250x187 (< 360)
        assertEquals(8, ClipImageCache.calculateInSampleSize(4000, 3000, 360, 150))
    }

    @Test
    fun invalidDimensionsSafelyReturnOne() {
        assertEquals(1, ClipImageCache.calculateInSampleSize(0, 100, 360, 150))
        assertEquals(1, ClipImageCache.calculateInSampleSize(100, 100, 0, 150))
    }
}
