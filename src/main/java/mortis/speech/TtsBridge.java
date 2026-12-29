package mortis.speech;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;

import mortis.utils.AppPaths;
import mortis.utils.Env;

public class TtsBridge implements Speech, SpeechOutput {
    private Process process;
    private BufferedWriter writer;
    private BufferedReader reader;

    public void start() throws IOException {
        String pythonExecutable = Env.get("MORTIS_PYTHON_EXECUTABLE", "python3");
        String script = Env.getPath("MORTIS_TTS_SCRIPT", AppPaths.script("tts.py")).toString();

        ProcessBuilder pb = new ProcessBuilder(pythonExecutable, "-u", script);
        pb.redirectErrorStream(false);
        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
        this.process = pb.start();
        this.writer = new BufferedWriter(new OutputStreamWriter(process.getOutputStream()));
        this.reader = new BufferedReader(new InputStreamReader(process.getInputStream()));

        String ready = reader.readLine();
        if (ready == null || !ready.equals("READY")) {
            throw new IOException("TTS process did not start correctly, got: " + ready);
        }
    }

    public void speak(String text) throws IOException {
        String sanitized = text.replace("\n", " ").replace("\r", " ");
        writer.write(sanitized);
        writer.newLine();
        writer.flush();

        String line = reader.readLine();
        if (line == null) {
            throw new IOException("TTS process closed the pipe unexpectedly");
        }
        if (line.startsWith("ERROR:")) {
            throw new IOException("TTS error: " + line.substring(6));
        }
    }

   @Override
    public void shutdown() throws IOException {
            if (writer != null) {
                writer.write("__EXIT__");
                writer.newLine();
                writer.flush();
                writer.close();
            }
            if (reader != null) reader.close();
            if (process != null) {
                try {
                    boolean exited = process.waitFor(2, java.util.concurrent.TimeUnit.SECONDS);
                    if (!exited) {
                        process.destroyForcibly();
                    }
                } catch (InterruptedException e) {
                    process.destroyForcibly();
                }
            }
    
    }
}