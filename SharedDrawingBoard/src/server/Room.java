package server;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

import common.Message;
import common.Operation;
import common.RuleConfig;
import common.RuleState;
import server.rule.RuleManager;

public class Room {

    private final String roomName;

    private ClientHandler owner;

    private final List<ClientHandler> clients = new ArrayList<>();

    private final Map<String, Operation> currentObjects =
        new LinkedHashMap<>();

    private final Deque<Message> undoStack = new ArrayDeque<>();
    private final Deque<Message> redoStack = new ArrayDeque<>();

    private final RuleManager ruleManager;

    public Room(
            String roomName,
            BiConsumer<Message.Type, RuleState> stateListener) {

        this.roomName = roomName;
        this.ruleManager = new RuleManager(this, stateListener);
    }

    public String getRoomName() {
        return roomName;
    }

    public ClientHandler getOwner() {
        return owner;
    }

    public List<ClientHandler> getClients() {
        return new ArrayList<>(clients);
    }

    public Map<String, Operation> getCurrentObjects() {
        return currentObjects;
    }

    public Deque<Message> getUndoStack() {
        return undoStack;
    }

    public Deque<Message> getRedoStack() {
        return redoStack;
    }

    public RuleConfig getRuleConfig() {
        return ruleManager.getConfig();
    }

    public RuleState getRuleState() {
        return ruleManager.getState();
    }

    public void addClient(ClientHandler client) {
        clients.add(client);

        if (owner == null) {
            owner = client;
        }

        ruleManager.onClientJoined(client);
    }

    public void removeClient(ClientHandler client) {
        clients.remove(client);

        ruleManager.onClientLeft(client);

        if (owner == client) {
            owner = clients.isEmpty() ? null : clients.get(0);
        }
    }

    public boolean transferOwner(
            ClientHandler currentOwner,
            ClientHandler newOwner) {

        if (owner != currentOwner || !clients.contains(newOwner)) {
            return false;
        }

        owner = newOwner;
        return true;
    }

    public boolean setRule(
            ClientHandler requester,
            RuleConfig config) {

        if (owner != requester || config == null) {
            return false;
        }

        ruleManager.changeRule(config);
        return true;
    }

    public boolean canDraw(ClientHandler client) {
        return ruleManager.canDraw(client);
    }

    public boolean setDrawPermission(
            ClientHandler requester,
            String targetName,
            boolean allowed) {

        if (owner != requester || targetName == null
                || targetName.isBlank()) {
            return false;
        }

        return ruleManager.setDrawPermission(targetName, allowed);
    }

    public void close() {
        ruleManager.stop();
    }

    public boolean isEmpty() {
        return clients.isEmpty();
    }
}