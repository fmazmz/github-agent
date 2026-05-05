package org.fmazmz.githubagent.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class LlmCostTrackingService {

    private static final Logger log = LoggerFactory.getLogger(LlmCostTrackingService.class);
    private static final BigDecimal ONE_MILLION = BigDecimal.valueOf(1_000_000L);

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Path logFilePath;
    private final Map<String, BigDecimal> inputRatesByModel = new ConcurrentHashMap<>();
    private final Map<String, BigDecimal> outputRatesByModel = new ConcurrentHashMap<>();
    private final AtomicLong totalPromptTokens = new AtomicLong();
    private final AtomicLong totalCompletionTokens = new AtomicLong();
    private BigDecimal totalCostUsd = BigDecimal.ZERO;

    public LlmCostTrackingService(
            @Value("${llm.cost.log-path:data/llm-usage/usage.jsonl}") String logPath,
            @Value("${llm.cost.default-input-usd-per-1m:2.00}") BigDecimal defaultInputUsdPer1M,
            @Value("${llm.cost.default-output-usd-per-1m:8.00}") BigDecimal defaultOutputUsdPer1M,
            @Value("${llm.cost.models.gpt-4.1.input-usd-per-1m:2.00}") BigDecimal gpt41InputUsdPer1M,
            @Value("${llm.cost.models.gpt-4.1.output-usd-per-1m:8.00}") BigDecimal gpt41OutputUsdPer1M,
            @Value("${llm.cost.models.gpt-4.1-mini.input-usd-per-1m:0.40}") BigDecimal gpt41MiniInputUsdPer1M,
            @Value("${llm.cost.models.gpt-4.1-mini.output-usd-per-1m:1.60}") BigDecimal gpt41MiniOutputUsdPer1M
    ) {
        this.logFilePath = Path.of(logPath).toAbsolutePath().normalize();
        this.inputRatesByModel.put("default", defaultInputUsdPer1M);
        this.outputRatesByModel.put("default", defaultOutputUsdPer1M);
        this.inputRatesByModel.put("gpt-4.1", gpt41InputUsdPer1M);
        this.outputRatesByModel.put("gpt-4.1", gpt41OutputUsdPer1M);
        this.inputRatesByModel.put("gpt-4.1-mini", gpt41MiniInputUsdPer1M);
        this.outputRatesByModel.put("gpt-4.1-mini", gpt41MiniOutputUsdPer1M);
        ensureLogPath();
    }

    public synchronized Map<String, Object> recordOpenAiCall(
            String model,
            int promptTokens,
            int completionTokens,
            Map<String, Object> metadata
    ) {
        BigDecimal inputRate = inputRatesByModel.getOrDefault(model, inputRatesByModel.get("default"));
        BigDecimal outputRate = outputRatesByModel.getOrDefault(model, outputRatesByModel.get("default"));

        BigDecimal promptCost = BigDecimal.valueOf(promptTokens)
                .multiply(inputRate)
                .divide(ONE_MILLION, 8, RoundingMode.HALF_UP);
        BigDecimal completionCost = BigDecimal.valueOf(completionTokens)
                .multiply(outputRate)
                .divide(ONE_MILLION, 8, RoundingMode.HALF_UP);
        BigDecimal totalCost = promptCost.add(completionCost).setScale(8, RoundingMode.HALF_UP);

        totalPromptTokens.addAndGet(promptTokens);
        totalCompletionTokens.addAndGet(completionTokens);
        totalCostUsd = totalCostUsd.add(totalCost).setScale(8, RoundingMode.HALF_UP);

        Map<String, Object> event = new LinkedHashMap<>();
        event.put("timestamp", Instant.now().toString());
        event.put("provider", "openai");
        event.put("model", model);
        event.put("promptTokens", promptTokens);
        event.put("completionTokens", completionTokens);
        event.put("totalTokens", promptTokens + completionTokens);
        event.put("promptCostUsd", promptCost);
        event.put("completionCostUsd", completionCost);
        event.put("totalCostUsd", totalCost);
        event.put("runningTotals", Map.of(
                "promptTokens", totalPromptTokens.get(),
                "completionTokens", totalCompletionTokens.get(),
                "totalTokens", totalPromptTokens.get() + totalCompletionTokens.get(),
                "totalCostUsd", totalCostUsd
        ));
        event.put("metadata", metadata == null ? Map.of() : metadata);

        appendEvent(event);
        log.info("LLM usage model={} promptTokens={} completionTokens={} callCostUsd={} runningTotalUsd={}",
                model, promptTokens, completionTokens, totalCost, totalCostUsd);
        return event;
    }

    private void ensureLogPath() {
        try {
            Path parent = logFilePath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            if (!Files.exists(logFilePath)) {
                Files.createFile(logFilePath);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Unable to initialize LLM usage log path: " + logFilePath, e);
        }
    }

    private void appendEvent(Map<String, Object> event) {
        try {
            String line = objectMapper.writeValueAsString(event) + System.lineSeparator();
            Files.writeString(logFilePath, line, StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.APPEND);
        } catch (IOException e) {
            log.error("Failed to append LLM usage event to {}", logFilePath, e);
        }
    }
}
