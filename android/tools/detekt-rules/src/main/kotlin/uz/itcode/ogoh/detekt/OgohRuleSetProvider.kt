package uz.itcode.ogoh.detekt

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider

class OgohRuleSetProvider : RuleSetProvider {
    override val ruleSetId: String = "ogoh"

    override fun instance(config: Config): RuleSet = RuleSet(ruleSetId, listOf(DesignTokensOnly(config)))
}
