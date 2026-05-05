package org.fmazmz.githubagent.instructions;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AgentInstructionService {

    private static final Logger log = LoggerFactory.getLogger(AgentInstructionService.class);
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Path storagePath;

    public AgentInstructionService(@Value("${agent.instructions.storage-path:data/agent-instructions}") String storagePath) {
        this.storagePath = Path.of(storagePath).toAbsolutePath().normalize();
        ensureStorage();
    }

    public Map<String, Object> createInstruction(
            String agentName,
            String purpose,
            List<String> responsibilities,
            List<String> inputs,
            List<String> doneCriteria
    ) {
        String createdAt = DateTimeFormatter.ISO_INSTANT.format(Instant.now());
        String id = DateTimeFormatter.ofPattern("yyyyMMddHHmmss").format(java.time.ZonedDateTime.now()) + "-" + UUID.randomUUID().toString().substring(0, 8);
        String safeName = slugify(agentName);
        Path file = storagePath.resolve(id + "-" + safeName + ".md");
        log.info("Creating agent instruction id={} agent={} path={}", id, agentName, file);

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("id", id);
        metadata.put("agentName", agentName);
        metadata.put("purpose", purpose);
        metadata.put("createdAt", createdAt);
        metadata.put("fileName", file.getFileName().toString());

        String content = renderMarkdown(agentName, purpose, responsibilities, inputs, doneCriteria);
        String payload = "---\n" + toYamlLike(metadata) + "\n---\n\n" + content;

        try {
            Files.writeString(file, payload, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to persist agent instruction", e);
        }

        Map<String, Object> result = new LinkedHashMap<>(metadata);
        result.put("content", content);
        result.put("path", file.toString());
        return result;
    }

    public List<Map<String, Object>> listInstructions() {
        try {
            List<Path> files = Files.list(storagePath)
                    .filter(path -> path.getFileName().toString().endsWith(".md"))
                    .sorted(Comparator.reverseOrder())
                    .toList();

            List<Map<String, Object>> output = new ArrayList<>();
            for (Path file : files) {
                output.add(readMetadata(file));
            }
            log.debug("Listed agent instructions count={}", output.size());
            return output;
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to list agent instructions", e);
        }
    }

    public Map<String, Object> getInstruction(String id) {
        try {
            Path file = Files.list(storagePath)
                    .filter(path -> path.getFileName().toString().startsWith(id + "-"))
                    .findFirst()
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Instruction not found for id: " + id));

            String raw = Files.readString(file, StandardCharsets.UTF_8);
            Map<String, Object> metadata = new LinkedHashMap<>(readMetadataFromRaw(raw));
            metadata.put("path", file.toString());
            metadata.put("raw", raw);
            log.debug("Fetched agent instruction id={} path={}", id, file);
            return metadata;
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to read agent instruction", e);
        }
    }

    public String renderMarkdown(
            String name,
            String purpose,
            List<String> responsibilities,
            List<String> inputs,
            List<String> done
    ) {
        return """
                # %s

                ## Purpose
                %s

                ## Responsibilities
                %s

                ## Inputs
                %s

                ## Done Criteria
                %s

                ## Guardrails
                - Keep changes small and reviewable.
                - Link all work to GitHub issues.
                - Prefer draft PRs until tests pass.
                - Update issue status as work progresses.
                """.formatted(
                name,
                purpose,
                bulletsOrFallback(responsibilities, "- Define role responsibilities"),
                bulletsOrFallback(inputs, "- Repository URL and branch strategy"),
                bulletsOrFallback(done, "- Opened PR linked to issue with passing checks")
        );
    }

    private void ensureStorage() {
        try {
            Files.createDirectories(storagePath);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to create instruction storage path: " + storagePath, e);
        }
    }

    private Map<String, Object> readMetadata(Path file) {
        try {
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            Map<String, Object> metadata = new LinkedHashMap<>(readMetadataFromRaw(raw));
            metadata.put("path", file.toString());
            return metadata;
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to parse instruction metadata", e);
        }
    }

    private Map<String, Object> readMetadataFromRaw(String raw) {
        if (!raw.startsWith("---")) {
            return Map.of("id", "unknown");
        }
        int closing = raw.indexOf("\n---\n", 4);
        if (closing < 0) {
            return Map.of("id", "unknown");
        }
        String metadataBlock = raw.substring(4, closing);
        String jsonLike = metadataBlock.lines()
                .filter(StringUtils::hasText)
                .map(line -> {
                    int split = line.indexOf(":");
                    if (split <= 0) {
                        return null;
                    }
                    String key = line.substring(0, split).trim();
                    String value = line.substring(split + 1).trim();
                    return "\"" + key + "\":\"" + value.replace("\"", "\\\"") + "\"";
                })
                .filter(StringUtils::hasText)
                .reduce((a, b) -> a + "," + b)
                .map(content -> "{" + content + "}")
                .orElse("{}");
        try {
            return objectMapper.readValue(jsonLike, MAP_TYPE);
        } catch (IOException e) {
            return Map.of("id", "unknown");
        }
    }

    private String toYamlLike(Map<String, Object> metadata) {
        return metadata.entrySet()
                .stream()
                .map(entry -> entry.getKey() + ": " + String.valueOf(entry.getValue()).replace("\n", " "))
                .reduce((a, b) -> a + "\n" + b)
                .orElse("");
    }

    private String bulletsOrFallback(List<String> values, String fallback) {
        if (values == null || values.isEmpty()) {
            return fallback;
        }
        return values.stream().map(item -> "- " + item).reduce((a, b) -> a + "\n" + b).orElse(fallback);
    }

    private String slugify(String value) {
        String normalized = value.toLowerCase().replaceAll("[^a-z0-9]+", "-");
        normalized = normalized.replaceAll("(^-+|-+$)", "");
        return normalized.isBlank() ? "agent" : normalized;
    }
}
