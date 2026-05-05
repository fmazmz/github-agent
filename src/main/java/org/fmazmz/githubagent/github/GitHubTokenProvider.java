package org.fmazmz.githubagent.github;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class GitHubTokenProvider {

    private final String configuredToken;

    public GitHubTokenProvider(@Value("${github.token:}") String configuredToken) {
        this.configuredToken = configuredToken;
    }

    public String getToken() {
        if (StringUtils.hasText(configuredToken)) {
            return configuredToken;
        }

        String envToken = System.getenv("GITHUB_TOKEN");
        if (StringUtils.hasText(envToken)) {
            return envToken;
        }

        try {
            Dotenv dotenv = Dotenv.configure().ignoreIfMalformed().ignoreIfMissing().load();
            String dotenvToken = dotenv.get("GITHUB_TOKEN");
            if (StringUtils.hasText(dotenvToken)) {
                return dotenvToken;
            }
        } catch (Exception ignored) {
            // Fall through to explicit error below.
        }

        throw new IllegalStateException(
                "GitHub token is missing. Set github.token or GITHUB_TOKEN in environment/.env.");
    }
}
