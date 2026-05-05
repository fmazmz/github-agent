package org.fmazmz.githubagent.config;

import org.fmazmz.githubagent.github.GitHubTokenProvider;
import org.fmazmz.githubagent.openai.OpenAiTokenProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import jakarta.annotation.PostConstruct;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;

@Component
public class StartupValidationService {

    private final GitHubTokenProvider gitHubTokenProvider;
    private final OpenAiTokenProvider openAiTokenProvider;
    private final String githubApiBaseUrl;
    private final String instructionStoragePath;
    private final boolean requireGithubTokenOnStartup;
    private final boolean requireOpenAiKeyOnStartup;

    public StartupValidationService(
            GitHubTokenProvider gitHubTokenProvider,
            OpenAiTokenProvider openAiTokenProvider,
            @Value("${github.api-base-url:https://api.github.com}") String githubApiBaseUrl,
            @Value("${agent.instructions.storage-path:data/agent-instructions}") String instructionStoragePath,
            @Value("${github.require-token-on-startup:false}") boolean requireGithubTokenOnStartup,
            @Value("${openai.require-key-on-startup:false}") boolean requireOpenAiKeyOnStartup
    ) {
        this.gitHubTokenProvider = gitHubTokenProvider;
        this.openAiTokenProvider = openAiTokenProvider;
        this.githubApiBaseUrl = githubApiBaseUrl;
        this.instructionStoragePath = instructionStoragePath;
        this.requireGithubTokenOnStartup = requireGithubTokenOnStartup;
        this.requireOpenAiKeyOnStartup = requireOpenAiKeyOnStartup;
    }

    @PostConstruct
    void validate() {
        validateGithubApiUrl();
        validateStoragePath();
        if (requireGithubTokenOnStartup) {
            gitHubTokenProvider.getToken();
        }
        if (requireOpenAiKeyOnStartup) {
            openAiTokenProvider.getToken();
        }
    }

    private void validateGithubApiUrl() {
        try {
            URI parsed = URI.create(githubApiBaseUrl);
            if (!StringUtils.hasText(parsed.getScheme()) || !StringUtils.hasText(parsed.getHost())) {
                throw new IllegalStateException("github.api-base-url must include scheme and host");
            }
        } catch (Exception e) {
            throw new IllegalStateException("Invalid github.api-base-url: " + githubApiBaseUrl, e);
        }
    }

    private void validateStoragePath() {
        try {
            Path path = Path.of(instructionStoragePath).toAbsolutePath().normalize();
            Files.createDirectories(path);
            if (!Files.isDirectory(path) || !Files.isWritable(path)) {
                throw new IllegalStateException("agent.instructions.storage-path must be a writable directory");
            }
        } catch (Exception e) {
            throw new IllegalStateException("Invalid agent.instructions.storage-path: " + instructionStoragePath, e);
        }
    }
}
