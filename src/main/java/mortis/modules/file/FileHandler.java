package mortis.modules.file;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.StandardCopyOption;

public class FileHandler {
    private final Path path;

    public FileHandler(Path path) {
        this.path = path;
    }

    public boolean createFile() throws IOException {
        Path parent = path.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        try {
            Files.createFile(path);
            return true;
        } catch (FileAlreadyExistsException e) {
            return false;
        }
    }

    public String readFile() throws IOException {
        return Files.readString(path, StandardCharsets.UTF_8);
    }

    public void writeFile(String content) throws IOException {
        Files.writeString(path, content, StandardCharsets.UTF_8);
    }

    public void writeFileAtomically(String content) throws IOException {
        Path parent = path.getParent();
        if (parent == null) {
            throw new IOException("Cannot safely replace a file without a parent directory.");
        }
        Path temporary = Files.createTempFile(parent, "mortis-edit-", ".tmp");
        try {
            Files.writeString(temporary, content, StandardCharsets.UTF_8);
            try {
                Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public void deleteFile() throws IOException {
        Files.delete(path);
    }
}
