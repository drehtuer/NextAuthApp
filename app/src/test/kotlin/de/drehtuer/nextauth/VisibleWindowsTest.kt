package de.drehtuer.nextauth

import kotlin.test.assertEquals
import org.junit.Test

class VisibleWindowsTest {
    private val events = mutableListOf<String>()
    private val windows = VisibleWindows(onReturned = { events += "returned" }, onLeft = { events += "left" })

    @Test
    fun `the user leaves and returns`() {
        windows.started()
        windows.stopped(isRecreated = false)
        windows.started()
        assertEquals(listOf("returned", "left", "returned"), events)
    }

    @Test
    fun `only the last window that disappears counts`() {
        windows.started()
        windows.started()
        windows.stopped(isRecreated = false)
        assertEquals(listOf("returned"), events)
        windows.stopped(isRecreated = false)
        assertEquals(listOf("returned", "left"), events)
    }

    @Test
    fun `turning the phone is not leaving`() {
        windows.started()
        windows.stopped(isRecreated = true)
        windows.started()
        assertEquals(listOf("returned", "returned"), events)
    }
}
