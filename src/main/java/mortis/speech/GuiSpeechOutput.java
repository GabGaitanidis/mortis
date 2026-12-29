package mortis.speech;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.function.Consumer;

public final class GuiSpeechOutput implements SpeechOutput {
    private final Queue<String> pendingMessages = new ArrayDeque<>();
    private Consumer<String> messageHandler;

    public synchronized void setMessageHandler(Consumer<String> handler) {
        messageHandler = handler;
        while (messageHandler != null && !pendingMessages.isEmpty()) {
            messageHandler.accept(pendingMessages.remove());
        }
    }

    @Override
    public synchronized void speak(String text) throws IOException {
        if (messageHandler == null) {
            pendingMessages.add(text);
        } else {
            messageHandler.accept(text);
        }
    }
}
