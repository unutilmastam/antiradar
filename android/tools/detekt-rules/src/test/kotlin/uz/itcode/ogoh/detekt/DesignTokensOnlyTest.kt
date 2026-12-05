package uz.itcode.ogoh.detekt

import io.gitlab.arturbosch.detekt.test.lint
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class DesignTokensOnlyTest {
    private val rule = DesignTokensOnly()

    @Test
    fun `reports literal hex color`() {
        val findings = rule.lint("val c = Color(0xFF0A0C0F)")
        assertEquals(1, findings.size)
    }

    @Test
    fun `reports literal dp and sp`() {
        val code = """
            val a = 16.dp
            val b = 1.75.dp
            val c = (-4).dp
            val d = 14.sp
        """.trimIndent()
        assertEquals(4, rule.lint(code).size)
    }

    @Test
    fun `allows tokens, zero and non-literal receivers`() {
        val code = """
            val a = OgohTheme.dimens.screenEdge
            val b = 0.dp
            val c = size.dp
            val d = Color(red = 1f, green = 0f, blue = 0f)
            val e = Color.Transparent
        """.trimIndent()
        assertEquals(0, rule.lint(code).size)
    }
}
