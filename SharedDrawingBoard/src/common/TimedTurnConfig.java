package common;

public final class TimedTurnConfig implements RuleConfig {

    private static final long serialVersionUID = 1L;

    public enum TurnOrder {
        RANDOM,      // 랜덤 순서
        SEQUENTIAL   // 순차 순서
    }

    private final int duration;
    private final TurnOrder turnOrder;

    public TimedTurnConfig(int duration, TurnOrder turnOrder) {
        if (duration <= 0) {
            throw new IllegalArgumentException("시간은 0보다 커야 합니다.");
        }

        if (turnOrder == null) {
            throw new IllegalArgumentException("턴 순서는 null일 수 없습니다.");
        }

        this.duration = duration;
        this.turnOrder = turnOrder;
    }

    @Override
    public RuleType getType() {
        return RuleType.TIMED_TURN;
    }

    public int getDuration() {
        return duration;
    }

    public TurnOrder getTurnOrder() {
        return turnOrder;
    }
}