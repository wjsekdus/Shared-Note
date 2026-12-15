package common;

import java.io.Serializable;

public class GeneralConfig implements RuleConfig, Serializable {
    private static final long serialVersionUID = 1L;
    @Override
    public RuleType getType() {
        return RuleType.NONE;
    }
}