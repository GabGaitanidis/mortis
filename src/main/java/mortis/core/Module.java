package mortis.core;
import java.io.IOException;
import java.net.URISyntaxException;

import mortis.speech.TtsBridge;

public interface Module  {
    String getName();
    String getDescription();
    String execute(Command command, TtsBridge ttsBridge) throws IOException, URISyntaxException, InterruptedException, Exception;
    
} 
