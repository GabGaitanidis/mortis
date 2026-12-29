package mortis.speech;

import java.io.IOException;

public interface SpeechOutput {
    void speak(String text) throws IOException;
}
