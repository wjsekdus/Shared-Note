package common;

import java.io.Serializable;

public interface RuleConfig extends Serializable {
    RuleType getType();
}