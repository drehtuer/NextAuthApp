package de.drehtuer.nextauth.ui.common

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import org.junit.Test

class TypedProblemTest {
    private val one = TextFieldState("s3cret")
    private val other = TextFieldState()
    private val problem = TypedProblem<String>(one, other)

    @Test
    fun `a problem is gone when one of its fields changes`() {
        assertNull(problem.current)
        problem.current = "wrong"
        assertEquals("wrong", problem.current)
        other.setTextAndPlaceCursorAtEnd("a")
        assertNull(problem.current)
        problem.current = "still wrong"
        assertEquals("still wrong", problem.current)
        problem.current = null
        assertNull(problem.current)
    }

    @Test
    fun `the screen gets the same problem again after the content has changed`() {
        val shown by derivedStateOf { problem.current }
        problem.current = "wrong"
        assertEquals("wrong", shown)
        one.setTextAndPlaceCursorAtEnd("other")
        assertNull(shown)
        problem.current = "wrong"
        assertEquals("wrong", shown)
    }

    @Test
    fun `its text form does not contain what was typed`() {
        problem.current = "wrong"
        assertFalse("s3cret" in problem.toString())
    }
}
