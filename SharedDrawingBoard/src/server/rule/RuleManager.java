package server.rule;

import java.util.function.BiConsumer;

import common.GeneralConfig;
import common.Message;
import common.RuleConfig;
import common.RuleState;
import server.ClientHandler;
import server.Room;

public class RuleManager {

    private final Room room;
    private final BiConsumer<Message.Type, RuleState> stateListener;

    private RoomRule currentRule;
    private RuleConfig currentConfig;

    public RuleManager(
            Room room,
            BiConsumer<Message.Type, RuleState> stateListener) {

        this.room = room;
        this.stateListener = stateListener;
    }

    public synchronized void changeRule(RuleConfig config) {
        if (currentRule != null) {
            currentRule.stop();
            currentRule = null;
        }

        currentConfig = config;

        if (config instanceof GeneralConfig) {
            return;
        }

        currentRule = RuleFactory.create(config, room, stateListener);
        currentRule.start();
    }

    public synchronized boolean canDraw(ClientHandler client) {
        return currentRule == null || currentRule.canDraw(client);
    }

    public synchronized void onClientJoined(ClientHandler client) {
        if (currentRule != null) {
            currentRule.onClientJoined(client);
        }
    }

    public synchronized void onClientLeft(ClientHandler client) {
        if (currentRule != null) {
            currentRule.onClientLeft(client);
        }
    }

    public synchronized boolean setDrawPermission(
            String userName, boolean allowed) {

        if (!(currentRule instanceof PermissionManageableRule rule)) {
            return false;
        }

        return rule.setDrawPermission(userName, allowed);
    }

    public synchronized RuleConfig getConfig() {
        return currentConfig;
    }

    public synchronized RuleState getState() {
        if (currentRule == null) {
            return new RuleState(null, null, new String[0]);
        }

        return currentRule.getState();
    }

    public synchronized void stop() {
        if (currentRule != null) {
            currentRule.stop();
            currentRule = null;
            currentConfig = null;
        }
    }
}