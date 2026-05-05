package org.fmazmz.githubagent.openai;

import io.github.cdimascio.dotenv.Dotenv;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class OpenAiTokenProvider {

    private final String configuredToken;

    public OpenAiTokenProvider(@Value("${openai.api-key:}") String configuredToken) {
        this.configuredToken = configuredToken;
    }

    public String getToken() {
        if (StringUtils.hasText(configuredToken)) {
            return configuredToken;
        }

        String envToken = System.getenv("OPENAI_API_KEY");
        if (StringUtils.hasText(envToken)) {
            return envToken;
        }

        try {
            Dotenv dotenv = Dotenv.configure().ignoreIfMalformed().ignoreIfMissing().load();
            String dotenvToken = dotenv.get("OPENAI_API_KEY");
            if (StringUtils.hasText(dotenvToken)) {
                return dotenvToken;
            }
        } catch (Exception ignored) {
            // Fall through to explicit error below.
        }

        throw new IllegalStateException(
                "OpenAI API key is missing. Set openai.api-key or OPENAI_API_KEY in environment/.env.");
    }
}
