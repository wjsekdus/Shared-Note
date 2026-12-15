package server.rule;

import common.RuleState;
import server.ClientHandler;

public interface RoomRule {
    void start();
    void stop();

    boolean canDraw(ClientHandler client);

    void onClientJoined(ClientHandler client);
    void onClientLeft(ClientHandler client);

    RuleState getState();
}