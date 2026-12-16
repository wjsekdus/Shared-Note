package server.rule;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

import common.Message;
import common.RuleState;
import common.TimedTurnConfig;
import server.ClientHandler;
import server.Room;

public class TimedTurnRule implements RoomRule {

    private final Room room;
    private final TimedTurnConfig config;
    private final BiConsumer<Message.Type, RuleState> stateListener;

    private final List<ClientHandler> turnOrder = new ArrayList<>();

    private ScheduledExecutorService scheduler;

    private int currentIndex;

    public TimedTurnRule(
            Room room,
            TimedTurnConfig config,
            BiConsumer<Message.Type, RuleState> stateListener) {

        this.room = room;
        this.config = config;
        this.stateListener = stateListener;

        turnOrder.addAll(room.getClients());

        if (config.getTurnOrder() == TimedTurnConfig.TurnOrder.RANDOM) {
            Collections.shuffle(turnOrder);
        }
    }

    @Override
    public synchronized void start() {

        if (turnOrder.isEmpty()) {
            return;
        }

        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "Turn-Timer");
            thread.setDaemon(true);
            return thread;
        });

        scheduler.scheduleAtFixedRate(
            this::advanceTurn,
            config.getDuration(),
            config.getDuration(),
            TimeUnit.SECONDS
        );
    }

    private void advanceTurn() {

        RuleState state;

        synchronized (this) {
            if (turnOrder.isEmpty()) {
                return;
            }

            if (config.getTurnOrder() == TimedTurnConfig.TurnOrder.RANDOM) {
                currentIndex = (int) (Math.random() * turnOrder.size());
            } else {
                currentIndex = (currentIndex + 1) % turnOrder.size();
            }

            state = getState();
        }

        stateListener.accept(Message.Type.TURN_CHANGED, state);
    }
    @Override
    public synchronized void stop() {

        if (scheduler != null) {
            scheduler.shutdownNow();
            scheduler = null;
        }

        turnOrder.clear();
        currentIndex = 0;
    }

    @Override
    public synchronized boolean canDraw(ClientHandler client) {

        if (turnOrder.isEmpty()) {
            return false;
        }

        return turnOrder.get(currentIndex) == client;
    }

    @Override
    public synchronized void onClientJoined(ClientHandler client) {
        if (!turnOrder.contains(client)) {
            turnOrder.add(client);
        }
    }

    @Override
    public void onClientLeft(ClientHandler client) {

        RuleState state;

        synchronized (this) {
            int removedIndex = turnOrder.indexOf(client);

            if (removedIndex < 0) {
                return;
            }

            turnOrder.remove(removedIndex);

            if (turnOrder.isEmpty()) {
                currentIndex = 0;
                return;
            }

            if (removedIndex < currentIndex) {
                currentIndex--;
            } else if (removedIndex == currentIndex
                    && currentIndex >= turnOrder.size()) {
                currentIndex = 0;
            }

            state = getState();
        }

        stateListener.accept(Message.Type.TURN_CHANGED, state);
    }

    @Override
    public synchronized RuleState getState() {

        String currentUser = null;

        if (!turnOrder.isEmpty()) {
            currentUser = turnOrder.get(currentIndex).getUserName();
        }

        return new RuleState(
            config,
            currentUser,
            new String[0]
        );
    }
}