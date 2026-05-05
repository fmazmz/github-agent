package org.fmazmz.githubagent.openai;

import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import com.openai.models.ChatModel;
import com.openai.models.chat.completions.ChatCompletion;
import com.openai.models.chat.completions.ChatCompletionCreateParams;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.fmazmz.githubagent.llm.LlmCostTrackingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class OpenAiService {

    private static final Logger log = LoggerFactory.getLogger(OpenAiService.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final OpenAiTokenProvider tokenProvider;
    private final LlmCostTrackingService llmCostTrackingService;
    private final String defaultModel;

    public OpenAiService(
            OpenAiTokenProvider tokenProvider,
            LlmCostTrackingService llmCostTrackingService,
            @Value("${openai.model:gpt-4.1-mini}") String defaultModel
    ) {
        this.tokenProvider = tokenProvider;
        this.llmCostTrackingService = llmCostTrackingService;
        this.defaultModel = defaultModel;
    }

    public ChatCompletion chatCompletion(String prompt, String model) {
        String selectedModel = (model == null || model.isBlank()) ? defaultModel : model;
        log.debug("OpenAI chat completion model={} promptLength={}", selectedModel, prompt.length());
        OpenAIClient client = OpenAIOkHttpClient.builder()
                .apiKey(tokenProvider.getToken())
                .build();

        ChatCompletionCreateParams params = ChatCompletionCreateParams.builder()
                .addUserMessage(prompt)
                .model(ChatModel.of(selectedModel))
                .build();

        ChatCompletion completion = client.chat().completions().create(params);
        recordCostAndTokens(selectedModel, prompt, completion);
        return completion;
    }

    @SuppressWarnings("unchecked")
    public String completionText(String prompt, String model) {
        ChatCompletion completion = chatCompletion(prompt, model);
        Map<String, Object> root = objectMapper.convertValue(completion, Map.class);
        Object choicesObj = root.get("choices");
        if (choicesObj instanceof List<?> choices && !choices.isEmpty()) {
            Object first = choices.getFirst();
            if (first instanceof Map<?, ?> firstMap) {
                Object messageObj = firstMap.get("message");
                if (messageObj instanceof Map<?, ?> messageMap) {
                    Object content = messageMap.get("content");
                    if (content != null) {
                        return String.valueOf(content);
                    }
                }
            }
        }
        throw new IllegalStateException("OpenAI completion returned no text content");
    }

    @SuppressWarnings("unchecked")
    private void recordCostAndTokens(String model, String prompt, ChatCompletion completion) {
        Map<String, Object> root = objectMapper.convertValue(completion, Map.class);
        Map<String, Object> usage = asMap(root.get("usage"));
        int promptTokens = asInt(usage.get("prompt_tokens"));
        int completionTokens = asInt(usage.get("completion_tokens"));
        Map<String, Object> metadata = Map.of(
                "traceId", UUID.randomUUID().toString(),
                "promptLength", prompt.length()
        );
        llmCostTrackingService.recordOpenAiCall(model, promptTokens, completionTokens, metadata);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object value) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return Map.of();
    }

    private int asInt(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        return 0;
    }
}
