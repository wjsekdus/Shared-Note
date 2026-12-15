package common;

public final class DrawingPermissionConfig implements RuleConfig {

    private static final long serialVersionUID = 1L;

    @Override
    public RuleType getType() {
        return RuleType.DRAWING_PERMISSION;
    }
}