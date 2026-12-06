package uz.itcode.ogoh.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtConstantExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtPrefixExpression

/**
 * CLAUDE.md design rule: outside `:core:designsystem` there are no literal colors
 * (`Color(0x...)`) and no literal sizes (`16.dp`, `14.sp`). Use design-system tokens.
 * `0.dp` is allowed (it is "no size", not a design value).
 */
class DesignTokensOnly(config: Config = Config.empty) : Rule(config) {
    override val issue = Issue(
        id = "DesignTokensOnly",
        severity = Severity.Style,
        description = "Literal colors and dp/sp sizes are only allowed in :core:designsystem. Use tokens.",
        debt = Debt.FIVE_MINS,
    )

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        if (expression.calleeExpression?.text != "Color") return
        val first = expression.valueArguments.firstOrNull()?.getArgumentExpression()?.text ?: return
        if (first.startsWith("0x") || first.startsWith("0X")) {
            report(CodeSmell(issue, Entity.from(expression), "Literal color $first: use OgohTheme.colors"))
        }
    }

    override fun visitDotQualifiedExpression(expression: KtDotQualifiedExpression) {
        super.visitDotQualifiedExpression(expression)
        val isSizeUnit = expression.selectorExpression?.text in SIZE_UNITS
        val number = unwrapNumber(expression.receiverExpression)?.text?.trimEnd('f', 'F', 'L')?.toDoubleOrNull()
        if (isSizeUnit && number != null && number != 0.0) {
            report(
                CodeSmell(
                    issue,
                    Entity.from(expression),
                    "Literal size ${expression.text}: use OgohTheme.dimens or tokens",
                ),
            )
        }
    }

    private companion object {
        val SIZE_UNITS = setOf("dp", "sp")
    }

    private fun unwrapNumber(expression: KtExpression): KtConstantExpression? = when (expression) {
        is KtConstantExpression -> expression
        is KtParenthesizedExpression -> expression.expression?.let(::unwrapNumber)
        is KtPrefixExpression -> expression.baseExpression?.let(::unwrapNumber)
        else -> null
    }
}
