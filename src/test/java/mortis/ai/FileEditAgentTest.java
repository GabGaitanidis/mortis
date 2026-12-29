package mortis.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.google.gson.JsonObject;

class FileEditAgentTest {
    @TempDir
    Path directory;

    @Test
    void editsAndVerifiesTheRecentDesktopFile() throws Exception {
        withDesktopFile("print('debug')\nprint('keep')\n", target -> {
            JsonObject response = new JsonObject();
            response.addProperty("decision", "apply");
            response.addProperty("content", "print('keep')\n");
            GroqClient client = fakeClient(response.toString());

            String result = new FileEditAgent(client)
                    .editFile("example.py", "Remove the debug print line.");

            assertTrue(result.contains("verified example.py"));
            assertEquals("print('keep')\n", Files.readString(target));
        });
    }

    @Test
    void asksInsteadOfWritingWhenTheEditIsAmbiguous() throws Exception {
        withDesktopFile("first line\nsecond line\n", target -> {
            JsonObject response = new JsonObject();
            response.addProperty("decision", "ask_user");
            response.addProperty("message", "Which line should I remove?");

            String result = new FileEditAgent(fakeClient(response.toString()))
                    .editFile("example.py", "Remove one line.");

            assertEquals("Which line should I remove?", result);
            assertEquals("first line\nsecond line\n", Files.readString(target));
        });
    }

    @Test
    void refusesToOverwriteAFileChangedDuringTheEdit() throws Exception {
        withDesktopFile("original\n", target -> {
            JsonObject response = new JsonObject();
            response.addProperty("decision", "apply");
            response.addProperty("content", "edited\n");
            GroqClient client = new GroqClient() {
                @Override
                public String ask(String systemPrompt, String userPrompt) throws Exception {
                    Files.writeString(target, "changed by user\n");
                    return response.toString();
                }
            };

            assertThrows(IOException.class,
                    () -> new FileEditAgent(client).editFile("example.py", "Edit the first line."));
            assertEquals("changed by user\n", Files.readString(target));
        });
    }

    private GroqClient fakeClient(String response) {
        return new GroqClient() {
            @Override
            public String ask(String systemPrompt, String userPrompt) {
                assertTrue(userPrompt.contains("Complete current file contents:"));
                return response;
            }
        };
    }

    private void withDesktopFile(String content, FileTest test) throws Exception {
        Path desktop = Files.createDirectories(directory.resolve("Desktop"));
        Path target = Files.writeString(desktop.resolve("example.py"), content);
        String originalUserHome = System.getProperty("user.home");
        try {
            System.setProperty("user.home", directory.toString());
            test.run(target);
        } finally {
            if (originalUserHome == null) {
                System.clearProperty("user.home");
            } else {
                System.setProperty("user.home", originalUserHome);
            }
        }
    }

    @FunctionalInterface
    private interface FileTest {
        void run(Path target) throws Exception;
    }
}
