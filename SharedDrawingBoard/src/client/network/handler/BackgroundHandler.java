package client.network.handler;

import client.core.OperationApplier;
import client.network.ClientMessageHandler;
import client.ui.MainFrame;
import common.Message;

public class BackgroundHandler implements ClientMessageHandler {
    public Message.Type getType() { return Message.Type.BACKGROUND_CHANGED; }

    public void handle(Message message, MainFrame frame, OperationApplier applier) {
        frame.updateBackground(message.getBackground());
    }
}
