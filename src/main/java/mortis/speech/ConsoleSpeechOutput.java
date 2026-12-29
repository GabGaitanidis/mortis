package mortis.speech;

public class ConsoleSpeechOutput implements SpeechOutput {
    @Override
    public void speak(String text) {
        if (text != null && !text.isBlank()) {
            System.out.println(text);
        }
    }
}
