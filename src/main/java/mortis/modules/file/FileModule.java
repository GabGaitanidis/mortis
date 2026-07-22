package mortis.modules.file;
import mortis.core.Module;

import java.io.IOException;

import mortis.core.*;
import java.nio.file.Path;


import mortis.speech.TtsBridge;

public class FileModule implements Module{

    @Override
    public String execute(Command command, TtsBridge ttsBridge) throws IOException {
        Object path = command.get("path");
        if (path == "") {
            path = "Desktop";
        }
        String fileRoot = Path.of(System.getProperty("user.home"), "Desktop").toString();
        FileHandler handler = new FileHandler(fileRoot + "/" + command.get("path")); 
        switch (command.getAction()) {
            case "create":
                try {
                    handler.createFile();
                    return "File created";
                } catch(IOException e ) {
                    return "I cannot create the file";
                }
            case "read":
                try {
                    String content = handler.readFile();
                    System.out.println(content);
                    return "File contents: " + content;
                } catch (Exception e) {
                    return "I cannot read the file";
                }

            case "write":
                try {
                    handler.writeFile((String) command.get("content"));
                    return "File written successfully";
                } catch (Exception e) {
                    return "I cannot write to the file";
                }

            case "delete":
                try {
                    handler.deleteFile();
                    return "File deleted successfully";
                } catch (Exception e) {
                    return "I cannot delete the file";
                }
            default:
                return "Something went wrong with actions";
            
        }
    }

    @Override
    public String getName() {
        return "file";
    }


    @Override
    public String getDescription() {
        return """
                - create_folder: params MUST include "path" (string)
      - create: params MUST include "path" (string)
      - write: params MUST include "path" (string) and "content" (string; use "" if no content was specified — if content is "", use action "create" instead)
      - read: params MUST include "path" (string)
      - delete: params MUST include "path" (string)

                """;
    }

}