package server.handler;

import common.Message;
import server.ClientConnection;
import server.MessageHandlerContext;
import server.ServerMessageHandler;
import server.room.Room;

public class SetBackgroundHandler implements ServerMessageHandler {
    public Message.Type getType() { return Message.Type.SET_BACKGROUND; }

    public void handle(Message message, ClientConnection sender, Room room, MessageHandlerContext context) {
        if (!room.setBackground(sender, message.getBackground())) return;
        Message update = Message.backgroundChanged(room.getBackground());
        for (ClientConnection client : room.getClients()) client.send(update);
    }
}
