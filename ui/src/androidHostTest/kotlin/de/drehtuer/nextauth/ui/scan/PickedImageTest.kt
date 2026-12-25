package de.drehtuer.nextauth.ui.scan

import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import org.junit.Test

class PickedImageTest {
    @Test
    fun `several images are read like one`() {
        val several = listOf<PickedImage>({ null }, { listOf("a") }, { listOf("b", "c") }, { emptyList() })
        runBlocking {
            assertEquals(listOf("a", "b", "c"), several.together()())
            assertNull(several.take(1).together()())
            assertEquals(emptyList(), listOf(several.first(), several.last()).together()())
        }
    }
}
