package mortis.core;
import java.io.IOException;
import java.net.URISyntaxException;

import mortis.speech.SpeechOutput;

public interface Module  {
    String getName();
    String getDescription();
    String execute(Command command, SpeechOutput speechOutput) throws IOException, URISyntaxException, InterruptedException, Exception;
} 
