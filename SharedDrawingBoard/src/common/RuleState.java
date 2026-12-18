package common;

import java.io.Serializable;

public final class RuleState implements Serializable {

    private static final long serialVersionUID = 1L;

    private final RuleConfig ruleConfig;
    private final String currentTurnUser;
    private final String[] drawAllowedUsers;

    public RuleState(
            RuleConfig ruleConfig,
            String currentTurnUser,
            String[] drawAllowedUsers) {

        this.ruleConfig = ruleConfig;
        this.currentTurnUser = currentTurnUser;
        this.drawAllowedUsers = drawAllowedUsers == null
                ? new String[0]
                : drawAllowedUsers.clone();
    }

    public RuleConfig getRuleConfig() {
        return ruleConfig;
    }

    public String getCurrentTurnUser() {
        return currentTurnUser;
    }

    public String[] getDrawAllowedUsers() {
        return drawAllowedUsers.clone();
    }

    public boolean hasRule() {
        return ruleConfig != null;
    }
}