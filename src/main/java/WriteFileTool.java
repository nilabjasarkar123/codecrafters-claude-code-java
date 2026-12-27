
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import com.fasterxml.jackson.databind.ObjectMapper;

public class WriteFileTool {

    @JsonPropertyDescription("The path of the file to write to")
    @JsonProperty("file_path")
    public String filePath;

    @JsonPropertyDescription("The content to write to the file")
    @JsonProperty("content")
    public String content;

    public String execute(LSPClient lspClient, ObjectMapper objectMapper,
                          Map<String, Integer> documentVersions) throws Exception {

        Path path = Path.of(filePath)
                .toAbsolutePath()
                .normalize();

        Files.writeString(path, content);

        if (lspClient != null) {
            String fileName = path.getFileName().toString();
            int dot = fileName.lastIndexOf('.');
            String extension = dot >= 0 ? fileName.substring(dot) : "";
            String languageId = lspClient.extensionToLanguage == null
                    ? null : lspClient.extensionToLanguage.get(extension);
            if (languageId != null && !languageId.isEmpty()) {
                String uri = path.toUri().toString();
                Integer previousVersion = documentVersions.get(uri);
                Map<String, Object> payload;
                if (previousVersion == null) {
                    payload = Map.of(
                            "method", "textDocument/didOpen",
                            "params", Map.of("textDocument", Map.of(
                                    "uri", uri,
                                    "languageId", languageId,
                                    "version", 1,
                                    "text", content)));
                } else {
                    int nextVersion = previousVersion + 1;
                    payload = Map.of(
                            "method", "textDocument/didChange",
                            "params", Map.of(
                                    "textDocument", Map.of("uri", uri, "version", nextVersion),
                                    "contentChanges", java.util.List.of(Map.of("text", content))));
                }
                lspClient.call("notify", objectMapper.writeValueAsString(payload));
                documentVersions.put(uri, previousVersion == null ? 1 : previousVersion + 1);
            }
        }

        return "Successfully wrote to " + filePath;
    }
}
