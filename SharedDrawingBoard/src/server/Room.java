
package server;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import common.Message;
import common.Operation;

public class Room {
    private final String roomName;
    private ClientHandler owner;
    private final List<ClientHandler> clients = new ArrayList<>();
    private final Map<String, Operation> currentObjects = new LinkedHashMap<>();

    private final Deque<Message> undoStack = new ArrayDeque<>();
    private final Deque<Message> redoStack = new ArrayDeque<>();

    public Room(String roomName) {
        this.roomName = roomName;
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

    public void addClient(ClientHandler client) {
        clients.add(client);

        if (owner == null) {
            owner = client;
        }
    }
    public void removeClient(ClientHandler client) {
        clients.remove(client);

        if (owner == client) {
            owner = clients.isEmpty() ? null : clients.get(0);
        }
    }
    public boolean transferOwner(ClientHandler currentOwner, ClientHandler newOwner) {  // 방장 변경
    	if (owner != currentOwner || !clients.contains(newOwner)) {
    		return false;
    	}
    	owner = newOwner;
    	return true;
    }
    
    public boolean isEmpty() {
        return clients.isEmpty();
    }
}