package com.goodtime.backend.domain;

public record RuleSet(Rule rahu, Rule yama, Rule gulika) {
    public static final RuleSet DEFAULT = new RuleSet(Rule.NOT_GOOD, Rule.NOT_GOOD, Rule.OKAY);

    public RuleSet withOverrides(RuleSet overrides) {
        if (overrides == null) return this;
        return new RuleSet(
                overrides.rahu == null ? rahu : overrides.rahu,
                overrides.yama == null ? yama : overrides.yama,
                overrides.gulika == null ? gulika : overrides.gulika);
    }
}
