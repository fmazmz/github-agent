package org.fmazmz.githubagent.bootstrap;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.fmazmz.githubagent.github.GitHubApiService;
import org.fmazmz.githubagent.github.GitHubOpsService;
import org.fmazmz.githubagent.instructions.AgentInstructionService;
import org.fmazmz.githubagent.openai.OpenAiService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Base64;

@Service
public class ProjectBootstrapService {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };
    private static final Logger log = LoggerFactory.getLogger(ProjectBootstrapService.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final GitHubOpsService gitHubOpsService;
    private final GitHubApiService gitHubApiService;
    private final AgentInstructionService agentInstructionService;
    private final OpenAiService openAiService;
    private final String architectModel;
    private final Path bootstrapDocsPath;

    public ProjectBootstrapService(
            GitHubOpsService gitHubOpsService,
            GitHubApiService gitHubApiService,
            AgentInstructionService agentInstructionService,
            OpenAiService openAiService,
            @Value("${openai.architect-model:gpt-4.1}") String architectModel,
            @Value("${agent.bootstrap.docs-path:data/bootstrap}") String bootstrapDocsPath
    ) {
        this.gitHubOpsService = gitHubOpsService;
        this.gitHubApiService = gitHubApiService;
        this.agentInstructionService = agentInstructionService;
        this.openAiService = openAiService;
        this.architectModel = architectModel;
        this.bootstrapDocsPath = Path.of(bootstrapDocsPath).toAbsolutePath().normalize();
        ensureBootstrapDocsPath();
    }

    public Map<String, Object> bootstrapFromPrompt(String prompt, String repoName, boolean isPrivate) {
        String generatedRepoName = StringUtils.hasText(repoName) ? repoName : suggestRepoName(prompt);
        log.info("Bootstrap started repo={} private={}", generatedRepoName, isPrivate);
        Object repoResponse = gitHubOpsService.createRepository(Map.of(
                "name", generatedRepoName,
                "description", truncate("Bootstrapped project: " + prompt, 350),
                "private", isPrivate,
                "autoInit", true,
                "hasIssues", true,
                "hasProjects", true,
                "hasWiki", false
        ));

        Map<String, Object> repo = asMap(repoResponse);
        String owner = extractOwner(repo);
        String repoActual = asString(repo.getOrDefault("name", generatedRepoName));
        log.info("Bootstrap repository created owner={} repo={}", owner, repoActual);

        Map<String, Object> lifecyclePlan = buildLifecyclePlan(prompt);
        List<Map<String, Object>> createdIssues = seedIssues(lifecyclePlan, owner, repoActual);
        List<Map<String, Object>> createdInstructions = seedInstructions(prompt, lifecyclePlan);
        Map<String, String> contextDocs = writeBootstrapContextDocs(prompt, repo, lifecyclePlan, createdIssues, createdInstructions);
        Map<String, String> repositoryDocs = pushContextDocsToRepository(owner, repoActual, contextDocs);
        log.info("Bootstrap complete repo={} issues={} instructions={}", repoActual, createdIssues.size(), createdInstructions.size());

        return Map.of(
                "repo", repo,
                "lifecyclePlan", lifecyclePlan,
                "issues", createdIssues,
                "agentInstructions", createdInstructions,
                "contextDocs", contextDocs,
                "repositoryDocs", repositoryDocs,
                "nextSteps", List.of(
                        "Assign issues to specialized agents based on phase and competency",
                        "Execute in thin vertical slices and open draft PRs early",
                        "Run architecture and risk reviews before integration milestones",
                        "Track velocity and unblockers weekly from issue board"
                )
        );
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> seedIssues(Map<String, Object> lifecyclePlan, String owner, String repo) {
        List<Map<String, Object>> templates = (List<Map<String, Object>>) lifecyclePlan.getOrDefault("issues", List.of());
        List<Map<String, Object>> issues = new ArrayList<>();
        for (Map<String, Object> template : templates) {
            String title = asString(template.get("title"));
            String body = asString(template.get("body"));
            List<String> acceptanceCriteria = asStringList(template.get("acceptanceCriteria"));
            String phase = asString(template.get("phase"));
            String ownerHint = asString(template.get("ownerRole"));

            String finalBody = body +
                    "\n\n## Acceptance Criteria\n" + bullets(acceptanceCriteria) +
                    "\n\n## Execution Metadata\n- Phase: " + phase +
                    "\n- Owner Role: " + ownerHint +
                    "\n- Source: bootstrap_lifecycle_planner";

            log.debug("Creating lifecycle issue repo={} title={} phase={}", repo, title, phase);
            Object issueResponse = gitHubApiService.createIssue(owner, repo, Map.of(
                    "title", title,
                    "body", finalBody
            ));
            issues.add(asMap(issueResponse));
        }
        return issues;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> seedInstructions(String prompt, Map<String, Object> lifecyclePlan) {
        List<Map<String, Object>> instructions = new ArrayList<>();
        log.debug("Creating bootstrap instructions for prompt");
        List<Map<String, Object>> agentProfiles = (List<Map<String, Object>>) lifecyclePlan.getOrDefault("agents", List.of());
        for (Map<String, Object> profile : agentProfiles) {
            String agentName = asString(profile.get("name"));
            String purpose = asString(profile.get("purpose"));
            List<String> responsibilities = asStringList(profile.get("responsibilities"));
            List<String> inputs = asStringList(profile.get("inputs"));
            List<String> doneCriteria = asStringList(profile.get("doneCriteria"));
            List<String> guardrails = asStringList(profile.get("guardrails"));

            // Expand instructions for senior execution quality and reliability.
            responsibilities = mergeAndSort(responsibilities, List.of(
                    "Perform architecture-impact analysis before coding",
                    "State assumptions and explicit trade-offs in each task update",
                    "Link implementation steps to issue acceptance criteria"
            ));
            doneCriteria = mergeAndSort(doneCriteria, List.of(
                    "Includes rollback and migration safety checks when relevant",
                    "Includes observability updates (logs/metrics/traces) when relevant",
                    "Includes security and performance validation notes"
            ));
            guardrails = mergeAndSort(guardrails, List.of(
                    "Avoid speculative refactors unrelated to current issue scope",
                    "Prefer deterministic, testable changes over clever abstractions",
                    "Escalate architectural risks early with clear mitigation options"
            ));

            String enrichedPurpose = purpose + "\n\nProject Prompt Context:\n" + prompt;
            Map<String, Object> stored = agentInstructionService.createInstruction(
                    agentName,
                    enrichedPurpose,
                    responsibilities,
                    inputs,
                    mergeAndSort(doneCriteria, guardrails)
            );
            instructions.add(stored);
        }
        return instructions;
    }

    private Map<String, Object> buildLifecyclePlan(String prompt) {
        String planningPrompt = """
                You are a principal software architect planning full project lifecycle execution.
                Create a strict JSON object with this shape only:
                {
                  "issues": [
                    {
                      "title": "string",
                      "body": "string",
                      "phase": "discovery|architecture|platform|implementation|quality|release|operations",
                      "ownerRole": "string",
                      "acceptanceCriteria": ["string", "..."]
                    }
                  ],
                  "agents": [
                    {
                      "name": "string",
                      "purpose": "string",
                      "responsibilities": ["string", "..."],
                      "inputs": ["string", "..."],
                      "doneCriteria": ["string", "..."],
                      "guardrails": ["string", "..."]
                    }
                  ]
                }
                Requirements:
                - Produce 10-14 issues spanning full lifecycle from discovery to operations.
                - Issues must be specific, testable, and sequenced for enterprise reliability.
                - Include at least 4 agent profiles: Architect, Planner, Implementer, QA/Release.
                - Do not include markdown fences, explanations, or extra keys.
                Product prompt:
                %s
                """.formatted(prompt);

        try {
            String raw = openAiService.completionText(planningPrompt, architectModel);
            String cleaned = stripFences(raw);
            Map<String, Object> plan = objectMapper.readValue(cleaned, MAP_TYPE);
            validatePlan(plan);
            return plan;
        } catch (Exception e) {
            log.warn("Model lifecycle planner failed, using deterministic fallback: {}", e.getMessage());
            return fallbackLifecyclePlan(prompt);
        }
    }

    @SuppressWarnings("unchecked")
    private void validatePlan(Map<String, Object> plan) {
        Object issues = plan.get("issues");
        Object agents = plan.get("agents");
        if (!(issues instanceof List<?> issuesList) || issuesList.size() < 8) {
            throw new IllegalStateException("Plan must contain at least 8 issues");
        }
        if (!(agents instanceof List<?> agentList) || agentList.size() < 3) {
            throw new IllegalStateException("Plan must contain at least 3 agents");
        }
    }

    private Map<String, Object> fallbackLifecyclePlan(String prompt) {
        List<Map<String, Object>> issues = List.of(
                issue("Product discovery and stakeholder alignment", "discovery", "Planner Agent", prompt),
                issue("Define architecture decision records (ADRs) and system boundaries", "architecture", "Architect Agent", prompt),
                issue("Design domain model, persistence strategy, and migration plan", "architecture", "Architect Agent", prompt),
                issue("Set up CI/CD pipeline and environment strategy", "platform", "Platform Agent", prompt),
                issue("Implement authentication and authorization backbone", "implementation", "Implementation Agent", prompt),
                issue("Implement core business workflow vertical slice", "implementation", "Implementation Agent", prompt),
                issue("Implement secondary workflows and error handling paths", "implementation", "Implementation Agent", prompt),
                issue("Add integration, contract, and performance tests", "quality", "QA Agent", prompt),
                issue("Run security hardening and dependency review", "quality", "QA Agent", prompt),
                issue("Prepare release checklist and production runbook", "release", "Release Agent", prompt),
                issue("Define observability dashboards and alert thresholds", "operations", "SRE Agent", prompt),
                issue("Post-release verification and incident response playbook", "operations", "SRE Agent", prompt)
        );

        List<Map<String, Object>> agents = List.of(
                agent("Architect Agent", "Owns system design and non-functional integrity"),
                agent("Planner Agent", "Owns sequencing, milestone control, and issue quality"),
                agent("Implementation Agent", "Owns feature delivery with tests and PR hygiene"),
                agent("QA and Release Agent", "Owns validation, release readiness, and production quality")
        );

        return Map.of("issues", issues, "agents", agents);
    }

    private Map<String, Object> issue(String title, String phase, String ownerRole, String prompt) {
        return Map.of(
                "title", title,
                "body", "Deliver this for project prompt: " + prompt,
                "phase", phase,
                "ownerRole", ownerRole,
                "acceptanceCriteria", List.of(
                        "Scope and decisions documented",
                        "Risks identified with mitigation",
                        "Artifacts linked in the issue"
                )
        );
    }

    private Map<String, Object> agent(String name, String purpose) {
        return Map.of(
                "name", name,
                "purpose", purpose,
                "responsibilities", List.of(
                        "Work issue-by-issue with explicit traceability",
                        "Publish progress and blockers early",
                        "Contribute to reliable delivery outcomes"
                ),
                "inputs", List.of("Project prompt", "GitHub issues", "Repository state", "Review feedback"),
                "doneCriteria", List.of("Deliverables complete", "Quality gates pass", "Risks documented"),
                "guardrails", List.of("No hidden assumptions", "No untested critical changes")
        );
    }

    private String bullets(List<String> items) {
        if (items == null || items.isEmpty()) {
            return "- Define measurable acceptance criteria";
        }
        return items.stream().map(item -> "- " + item).reduce((a, b) -> a + "\n" + b).orElse("- Deliver");
    }

    private List<String> mergeAndSort(List<String> source, List<String> extras) {
        List<String> merged = new ArrayList<>();
        if (source != null) {
            merged.addAll(source);
        }
        merged.addAll(extras);
        return merged.stream().distinct().sorted(Comparator.naturalOrder()).toList();
    }

    private String stripFences(String value) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            int lastFence = trimmed.lastIndexOf("```");
            if (firstNewline > 0 && lastFence > firstNewline) {
                return trimmed.substring(firstNewline + 1, lastFence).trim();
            }
        }
        return trimmed;
    }

    private Map<String, String> writeBootstrapContextDocs(
            String prompt,
            Map<String, Object> repo,
            Map<String, Object> lifecyclePlan,
            List<Map<String, Object>> issues,
            List<Map<String, Object>> instructions
    ) {
        String repoName = asString(repo.get("name"));
        String runId = String.valueOf(System.currentTimeMillis());
        Path runPath = bootstrapDocsPath.resolve(repoName + "-" + runId);
        try {
            Files.createDirectories(runPath);
            Path instructionsMd = runPath.resolve("instructions.md");
            Path planMd = runPath.resolve("plan.md");

            Files.writeString(instructionsMd, renderInstructionsDoc(prompt, repo, issues, instructions), StandardCharsets.UTF_8);
            Files.writeString(planMd, renderPlanDoc(prompt, repo, lifecyclePlan), StandardCharsets.UTF_8);

            log.info("Bootstrap context docs created repo={} instructions={} plan={}", repoName, instructionsMd, planMd);
            return Map.of(
                    "instructionsMd", instructionsMd.toString(),
                    "planMd", planMd.toString()
            );
        } catch (IOException e) {
            throw new IllegalStateException("Failed to write bootstrap context docs", e);
        }
    }

    private String renderInstructionsDoc(
            String prompt,
            Map<String, Object> repo,
            List<Map<String, Object>> issues,
            List<Map<String, Object>> instructions
    ) {
        String issueLines = issues.stream()
                .map(issue -> "- #" + asString(issue.get("number")) + " " + asString(issue.get("title")) + " (" + asString(issue.get("html_url")) + ")")
                .reduce((a, b) -> a + "\n" + b)
                .orElse("- No issues created");
        String instructionLines = instructions.stream()
                .map(inst -> "- " + asString(inst.get("agentName")) + ": " + asString(inst.get("path")))
                .reduce((a, b) -> a + "\n" + b)
                .orElse("- No instructions created");

        return """
                # Agent Execution Instructions

                ## Context
                - Repository: %s
                - Prompt: %s

                ## Mission
                Deliver this project in safe, reviewable slices while preserving architecture quality, test coverage, and operational readiness.

                ## Operating Procedure
                1. Read this file and `plan.md` before starting any issue.
                2. Pick one issue in dependency order (lowest blocking risk first).
                3. Define acceptance criteria and implementation notes in issue comments.
                4. Implement with tests and open a draft PR linked to the issue.
                5. Request review from QA/Review agent and resolve findings.
                6. Merge only after checks pass and rollout notes are documented.
                7. At issue start/end, update `docs/context-log.md` with:
                   - current issue number
                   - decisions taken and rationale
                   - blockers and open questions
                   - next immediate step for the next agent run

                ## Issue Queue
                %s

                ## Agent Instruction Files
                %s

                ## Reliability Guardrails
                - Prefer deterministic solutions over clever optimizations.
                - Add telemetry for critical flows and failure paths.
                - Include rollback plan for risky changes.
                - Keep each PR scoped to one issue when possible.
                - Never lose continuity: handoff state must be written to `docs/context-log.md`.
                """.formatted(
                asString(repo.get("full_name")),
                prompt,
                issueLines,
                instructionLines
        );
    }

    @SuppressWarnings("unchecked")
    private String renderPlanDoc(String prompt, Map<String, Object> repo, Map<String, Object> lifecyclePlan) {
        List<Map<String, Object>> plannedIssues = (List<Map<String, Object>>) lifecyclePlan.getOrDefault("issues", List.of());
        String phases = plannedIssues.stream()
                .map(issue -> "- " + asString(issue.get("phase")) + ": " + asString(issue.get("title")))
                .reduce((a, b) -> a + "\n" + b)
                .orElse("- No planned phases");

        return """
                # Delivery Plan

                ## Product Prompt
                %s

                ## Repository
                - %s

                ## Lifecycle Roadmap
                %s

                ## Execution Strategy
                - Deliver vertical slices through architecture, implementation, validation, and rollout.
                - Track blockers explicitly and escalate cross-cutting risks early.
                - Keep issue state and PR state synchronized continuously.
                - Maintain continuity notes in `docs/context-log.md` at each major step.

                ## Definition of Done
                - Requirements implemented and tested.
                - Security/performance checks completed for critical paths.
                - Operational runbook and release notes updated.
                - Issues and PRs linked for traceability.
                """.formatted(
                prompt,
                asString(repo.get("full_name")),
                phases
        );
    }

    private Map<String, String> pushContextDocsToRepository(String owner, String repo, Map<String, String> contextDocs) {
        String instructions = readFileSafe(contextDocs.get("instructionsMd"));
        String plan = readFileSafe(contextDocs.get("planMd"));
        String contextLog = """
                # Context Log

                Use this file as append-only handoff memory between agent runs.

                ## Entry Template
                - Timestamp:
                - Issue:
                - Agent Role:
                - Summary:
                - Decisions:
                - Blockers:
                - Next Step:
                """;

        upsertRepoTextFile(owner, repo, "docs/instructions.md", instructions, "chore: add agent execution instructions");
        upsertRepoTextFile(owner, repo, "docs/plan.md", plan, "chore: add project delivery plan");
        upsertRepoTextFile(owner, repo, "docs/context-log.md", contextLog, "chore: add context continuity log");

        return Map.of(
                "instructionsMd", "https://github.com/%s/%s/blob/master/docs/instructions.md".formatted(owner, repo),
                "planMd", "https://github.com/%s/%s/blob/master/docs/plan.md".formatted(owner, repo),
                "contextLogMd", "https://github.com/%s/%s/blob/master/docs/context-log.md".formatted(owner, repo)
        );
    }

    private void upsertRepoTextFile(String owner, String repo, String path, String text, String commitMessage) {
        String base64 = Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
        gitHubApiService.upsertRepositoryFile(owner, repo, path, Map.of(
                "message", commitMessage,
                "content", base64
        ));
    }

    private String readFileSafe(String path) {
        if (!StringUtils.hasText(path)) {
            return "";
        }
        try {
            return Files.readString(Path.of(path), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read context doc: " + path, e);
        }
    }

    private void ensureBootstrapDocsPath() {
        try {
            Files.createDirectories(bootstrapDocsPath);
        } catch (IOException e) {
            throw new IllegalStateException("Unable to initialize bootstrap docs path: " + bootstrapDocsPath, e);
        }
    }

    private String suggestRepoName(String prompt) {
        String slug = prompt.toLowerCase()
                .replaceAll("[^a-z0-9\\s-]", "")
                .trim()
                .replaceAll("\\s+", "-");
        if (!StringUtils.hasText(slug)) {
            return "mcp-product";
        }
        return truncate(slug, 80);
    }

    private String extractOwner(Map<String, Object> repo) {
        Object ownerObj = repo.get("owner");
        if (ownerObj instanceof Map<?, ?> ownerMap) {
            Object login = ownerMap.get("login");
            if (login != null) {
                return String.valueOf(login);
            }
        }
        Object fallback = repo.get("full_name");
        if (fallback != null) {
            String[] parts = String.valueOf(fallback).split("/");
            if (parts.length == 2) {
                return parts[0];
            }
        }
        throw new IllegalStateException("Could not resolve repository owner from create_repository response");
    }

    private String truncate(String value, int max) {
        if (!StringUtils.hasText(value) || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object value) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return new LinkedHashMap<>();
    }

    private String asString(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private List<String> asStringList(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }
}
