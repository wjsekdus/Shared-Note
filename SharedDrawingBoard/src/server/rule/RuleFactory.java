package server.rule;

import java.util.function.BiConsumer;

import common.DrawingPermissionConfig;
import common.Message;
import common.RuleConfig;
import common.TimedTurnConfig;
import server.Room;
import common.RuleState;

public final class RuleFactory {

    private RuleFactory() {
    }

    public static RoomRule create(
            RuleConfig config,
            Room room,
            BiConsumer<Message.Type, RuleState> stateListener) {

        if (config instanceof TimedTurnConfig timedConfig) {
            return new TimedTurnRule(
                room, timedConfig, stateListener
            );
        }

        if (config instanceof DrawingPermissionConfig) {
            return new DrawingPermissionRule(room);
        }

        throw new IllegalArgumentException("지원하지 않는 규칙입니다.");
    }
}