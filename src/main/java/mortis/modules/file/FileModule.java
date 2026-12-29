package mortis.modules.file;
import mortis.core.Module;

import java.io.IOException;

import mortis.core.*;
import java.nio.file.Path;
import java.nio.file.Files;


import mortis.speech.SpeechOutput;

public class FileModule implements Module{

    @Override
    public String execute(Command command, SpeechOutput speechOutput) throws IOException {
        Path target = resolvePath(command.get("path"));
        FileHandler handler = new FileHandler(target);
        switch (command.getAction()) {
            case "create":
                return handler.createFile() ? "File created." : "That file already exists.";
            case "read":
                return handler.readFile();

            case "write":
                Object content = command.get("content");
                if (content == null) {
                    throw new IllegalArgumentException("File content is required.");
                }
                handler.writeFile(content.toString());
                return "File written successfully.";

            case "delete":
                handler.deleteFile();
                return "File deleted successfully.";
            default:
                throw new IllegalArgumentException("Unknown file action: " + command.getAction());
            
        }
    }

    public static Path resolvePath(Object value) throws IOException {
        if (value == null || value.toString().isBlank()) {
            throw new IllegalArgumentException("A file path relative to Desktop is required.");
        }
        Path supplied = Path.of(value.toString());
        if (supplied.isAbsolute()) {
            throw new IllegalArgumentException("Use a path relative to Desktop.");
        }
        Path root = Path.of(System.getProperty("user.home"), "Desktop")
                .toAbsolutePath().normalize();
        Path canonicalRoot = Files.exists(root) ? root.toRealPath() : root;
        Path target = canonicalRoot.resolve(supplied).normalize();
        if (target.equals(canonicalRoot) || !target.startsWith(canonicalRoot)) {
            throw new IllegalArgumentException("File paths must stay inside Desktop.");
        }
        Path existing = target;
        while (existing != null && existing.startsWith(canonicalRoot)
                && !Files.exists(existing, java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
            existing = existing.getParent();
        }
        if (existing != null && existing.startsWith(canonicalRoot)
                && !existing.toRealPath().startsWith(canonicalRoot)) {
            throw new IllegalArgumentException("File paths must stay inside Desktop.");
        }
        return target;
    }

    @Override
    public String getName() {
        return "file";
    }


    @Override
    public String getDescription() {
        return """
            - create: Create a file. Params: {"path": "<path relative to Desktop>"}.
            - read: Read a file. Params: {"path": "<path relative to Desktop>"}.
            - write: Write to a file. Params: {"path": "<path relative to Desktop>", "content": "<text>"}.
            - delete: Delete a file. Params: {"path": "<path relative to Desktop>"}.
            """;
    }

}