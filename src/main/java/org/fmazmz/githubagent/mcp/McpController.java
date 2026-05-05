package org.fmazmz.githubagent.mcp;

import org.fmazmz.githubagent.bootstrap.ProjectBootstrapService;
import org.fmazmz.githubagent.github.GitHubApiService;
import org.fmazmz.githubagent.github.GitHubOpsService;
import org.fmazmz.githubagent.instructions.AgentInstructionService;
import org.fmazmz.githubagent.openai.OpenAiService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
public class McpController {

    private static final String MCP_VERSION = "2025-03-26";
    private static final Logger log = LoggerFactory.getLogger(McpController.class);
    private final GitHubApiService gitHubApiService;
    private final GitHubOpsService gitHubOpsService;
    private final AgentInstructionService agentInstructionService;
    private final ProjectBootstrapService projectBootstrapService;
    private final OpenAiService openAiService;

    public McpController(
            GitHubApiService gitHubApiService,
            GitHubOpsService gitHubOpsService,
            AgentInstructionService agentInstructionService,
            ProjectBootstrapService projectBootstrapService,
            OpenAiService openAiService
    ) {
        this.gitHubApiService = gitHubApiService;
        this.gitHubOpsService = gitHubOpsService;
        this.agentInstructionService = agentInstructionService;
        this.projectBootstrapService = projectBootstrapService;
        this.openAiService = openAiService;
    }

    @PostMapping(value = "/mcp", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> handle(@RequestBody Map<String, Object> request) {
        Object id = request.get("id");
        String method = asString(request.get("method"));
        Map<String, Object> params = asMap(request.get("params"));
        log.debug("MCP request received id={} method={}", id, method);

        try {
            Object result = switch (method) {
                case "initialize" -> initializeResult();
                case "tools/list" -> Map.of("tools", tools());
                case "tools/call" -> callTool(params);
                default -> throw new McpException("validation", "Unsupported MCP method: " + method);
            };
            log.debug("MCP request completed id={} method={}", id, method);
            return Map.of("jsonrpc", "2.0", "id", id, "result", result);
        } catch (McpException exception) {
            log.warn("MCP validation error id={} method={} message={}", id, method, exception.getMessage());
            return errorResponse(id, -32602, exception.category(), exception.getMessage());
        } catch (ResponseStatusException exception) {
            log.warn("MCP downstream API error id={} method={} message={}", id, method, exception.getReason());
            return errorResponse(id, -32001, "github_api", exception.getReason());
        } catch (Exception exception) {
            log.error("MCP internal error id={} method={}", id, method, exception);
            return errorResponse(id, -32000, "internal_error", exception.getMessage());
        }
    }

    private Map<String, Object> errorResponse(Object id, int code, String category, String message) {
        String safeMessage = StringUtils.hasText(message) ? message : "Unexpected error";
        return Map.of(
                "jsonrpc", "2.0",
                "id", id,
                "error", Map.of(
                        "code", code,
                        "message", safeMessage,
                        "data", Map.of("category", category)
                )
        );
    }

    private Object callTool(Map<String, Object> params) {
        String toolName = asString(params.get("name"));
        Map<String, Object> arguments = asMap(params.get("arguments"));
        log.info("MCP tool call tool={} argKeys={}", toolName, arguments.keySet());

        Object response = switch (toolName) {
            case "create_repository" -> gitHubOpsService.createRepository(createRepositoryPayload(arguments));
            case "list_repository_issues" -> gitHubApiService.listIssues(
                    required(arguments, "owner"),
                    required(arguments, "repo"),
                    enumOrDefault(arguments, "state", List.of("open", "closed", "all"), "open"),
                    intInRange(arguments, "perPage", 30, 1, 100)
            );
            case "create_repository_issue" -> gitHubApiService.createIssue(
                    required(arguments, "owner"),
                    required(arguments, "repo"),
                    issuePayload(arguments)
            );
            case "get_issue" -> gitHubApiService.getIssue(
                    required(arguments, "owner"),
                    required(arguments, "repo"),
                    requiredInt(arguments, "issueNumber")
            );
            case "list_pull_requests" -> gitHubApiService.listPullRequests(
                    required(arguments, "owner"),
                    required(arguments, "repo"),
                    enumOrDefault(arguments, "state", List.of("open", "closed", "all"), "open"),
                    intInRange(arguments, "perPage", 30, 1, 100)
            );
            case "create_pull_request" -> gitHubApiService.createPullRequest(
                    required(arguments, "owner"),
                    required(arguments, "repo"),
                    pullRequestPayload(arguments)
            );
            case "merge_pull_request" -> gitHubApiService.mergePullRequest(
                    required(arguments, "owner"),
                    required(arguments, "repo"),
                    requiredInt(arguments, "pullNumber"),
                    mergePayload(arguments)
            );
            case "create_agent_instruction" -> agentInstructionService.createInstruction(
                    requiredLength(arguments, "agentName", 2, 120),
                    requiredLength(arguments, "purpose", 5, 500),
                    asStringList(arguments.get("responsibilities")),
                    asStringList(arguments.get("inputs")),
                    asStringList(arguments.get("doneCriteria"))
            );
            case "list_agent_instructions" -> agentInstructionService.listInstructions();
            case "get_agent_instruction" -> agentInstructionService.getInstruction(required(arguments, "id"));
            case "bootstrap_project_from_prompt" -> projectBootstrapService.bootstrapFromPrompt(
                    requiredLength(arguments, "prompt", 5, 10_000),
                    stringOrDefault(arguments, "repoName", null),
                    boolOrDefault(arguments, "private", true)
            );
            case "openai_chat_completion" -> openAiService.chatCompletion(
                    requiredLength(arguments, "prompt", 2, 10_000),
                    stringOrDefault(arguments, "model", null)
            );
            default -> throw new McpException("validation", "Unknown tool: " + toolName);
        };

        return Map.of(
                "content", List.of(
                        Map.of(
                                "type", "text",
                                "text", response instanceof String s ? s : JsonHelper.toJson(response)
                        )
                )
        );
    }

    private Map<String, Object> initializeResult() {
        return Map.of(
                "protocolVersion", MCP_VERSION,
                "capabilities", Map.of("tools", Map.of()),
                "serverInfo", Map.of("name", "github-agent-mcp", "version", "0.2.0")
        );
    }

    private List<Map<String, Object>> tools() {
        return List.of(
                tool("create_repository", "Create a new repository under authenticated user account", Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "name", Map.of("type", "string", "minLength", 2, "maxLength", 100),
                                "description", Map.of("type", "string", "maxLength", 350),
                                "homepage", Map.of("type", "string", "maxLength", 200),
                                "private", Map.of("type", "boolean"),
                                "autoInit", Map.of("type", "boolean"),
                                "hasIssues", Map.of("type", "boolean"),
                                "hasProjects", Map.of("type", "boolean"),
                                "hasWiki", Map.of("type", "boolean"),
                                "gitignoreTemplate", Map.of("type", "string"),
                                "licenseTemplate", Map.of("type", "string")
                        ),
                        "required", List.of("name")
                )),
                tool("list_repository_issues", "List issues from a repository", Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "owner", Map.of("type", "string"),
                                "repo", Map.of("type", "string"),
                                "state", Map.of("type", "string", "enum", List.of("open", "closed", "all")),
                                "perPage", Map.of("type", "integer", "minimum", 1, "maximum", 100)
                        ),
                        "required", List.of("owner", "repo")
                )),
                tool("create_repository_issue", "Create a GitHub issue", Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "owner", Map.of("type", "string"),
                                "repo", Map.of("type", "string"),
                                "title", Map.of("type", "string", "minLength", 2, "maxLength", 256),
                                "body", Map.of("type", "string", "maxLength", 20000),
                                "labels", Map.of("type", "array", "items", Map.of("type", "string"))
                        ),
                        "required", List.of("owner", "repo", "title")
                )),
                tool("get_issue", "Get a single issue by number", Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "owner", Map.of("type", "string"),
                                "repo", Map.of("type", "string"),
                                "issueNumber", Map.of("type", "integer", "minimum", 1)
                        ),
                        "required", List.of("owner", "repo", "issueNumber")
                )),
                tool("list_pull_requests", "List pull requests from a repository", Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "owner", Map.of("type", "string"),
                                "repo", Map.of("type", "string"),
                                "state", Map.of("type", "string", "enum", List.of("open", "closed", "all")),
                                "perPage", Map.of("type", "integer", "minimum", 1, "maximum", 100)
                        ),
                        "required", List.of("owner", "repo")
                )),
                tool("create_pull_request", "Create a pull request", Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "owner", Map.of("type", "string"),
                                "repo", Map.of("type", "string"),
                                "title", Map.of("type", "string"),
                                "head", Map.of("type", "string"),
                                "base", Map.of("type", "string"),
                                "body", Map.of("type", "string"),
                                "draft", Map.of("type", "boolean")
                        ),
                        "required", List.of("owner", "repo", "title", "head", "base")
                )),
                tool("merge_pull_request", "Merge a pull request", Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "owner", Map.of("type", "string"),
                                "repo", Map.of("type", "string"),
                                "pullNumber", Map.of("type", "integer"),
                                "commitTitle", Map.of("type", "string"),
                                "commitMessage", Map.of("type", "string"),
                                "mergeMethod", Map.of("type", "string", "enum", List.of("merge", "squash", "rebase"))
                        ),
                        "required", List.of("owner", "repo", "pullNumber")
                )),
                tool("create_agent_instruction", "Create and persist markdown instructions for a specialized agent", Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "agentName", Map.of("type", "string", "minLength", 2, "maxLength", 120),
                                "purpose", Map.of("type", "string", "minLength", 5, "maxLength", 500),
                                "responsibilities", Map.of("type", "array", "items", Map.of("type", "string")),
                                "inputs", Map.of("type", "array", "items", Map.of("type", "string")),
                                "doneCriteria", Map.of("type", "array", "items", Map.of("type", "string"))
                        ),
                        "required", List.of("agentName", "purpose")
                )),
                tool("list_agent_instructions", "List all persisted agent instructions", Map.of(
                        "type", "object",
                        "properties", Map.of()
                )),
                tool("get_agent_instruction", "Fetch a persisted agent instruction by id", Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "id", Map.of("type", "string")
                        ),
                        "required", List.of("id")
                )),
                tool("bootstrap_project_from_prompt", "Create repo, seed issues, and create default agent instructions from one product prompt", Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "prompt", Map.of("type", "string", "minLength", 5, "maxLength", 10000),
                                "repoName", Map.of("type", "string", "minLength", 2, "maxLength", 100),
                                "private", Map.of("type", "boolean")
                        ),
                        "required", List.of("prompt")
                )),
                tool("openai_chat_completion", "Call OpenAI chat completion for planning and agent prompts", Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "prompt", Map.of("type", "string"),
                                "model", Map.of("type", "string", "description", "Optional model override")
                        ),
                        "required", List.of("prompt")
                ))
        );
    }

    private Map<String, Object> tool(String name, String description, Map<String, Object> schema) {
        return Map.of("name", name, "description", description, "inputSchema", schema);
    }

    private Map<String, Object> issuePayload(Map<String, Object> arguments) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", requiredLength(arguments, "title", 2, 256));
        putIfPresent(payload, "body", optionalMaxLength(arguments, "body", 20000));
        putIfPresent(payload, "labels", arguments.get("labels"));
        return payload;
    }

    private Map<String, Object> createRepositoryPayload(Map<String, Object> arguments) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("name", requiredLength(arguments, "name", 2, 100));
        payload.put("private", boolOrDefault(arguments, "private", true));
        payload.put("autoInit", boolOrDefault(arguments, "autoInit", true));
        payload.put("hasIssues", boolOrDefault(arguments, "hasIssues", true));
        payload.put("hasProjects", boolOrDefault(arguments, "hasProjects", true));
        payload.put("hasWiki", boolOrDefault(arguments, "hasWiki", false));
        putIfPresent(payload, "description", optionalMaxLength(arguments, "description", 350));
        putIfPresent(payload, "homepage", optionalMaxLength(arguments, "homepage", 200));
        putIfPresent(payload, "gitignoreTemplate", optionalMaxLength(arguments, "gitignoreTemplate", 100));
        putIfPresent(payload, "licenseTemplate", optionalMaxLength(arguments, "licenseTemplate", 100));
        return payload;
    }

    private Map<String, Object> pullRequestPayload(Map<String, Object> arguments) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", required(arguments, "title"));
        payload.put("head", required(arguments, "head"));
        payload.put("base", required(arguments, "base"));
        putIfPresent(payload, "body", arguments.get("body"));
        putIfPresent(payload, "draft", arguments.get("draft"));
        return payload;
    }

    private Map<String, Object> mergePayload(Map<String, Object> arguments) {
        Map<String, Object> payload = new LinkedHashMap<>();
        putIfPresent(payload, "commit_title", arguments.get("commitTitle"));
        putIfPresent(payload, "commit_message", arguments.get("commitMessage"));
        putIfPresent(payload, "merge_method", arguments.get("mergeMethod"));
        return payload;
    }

    private void putIfPresent(Map<String, Object> target, String key, Object value) {
        if (value != null) {
            target.put(key, value);
        }
    }

    private String required(Map<String, Object> arguments, String key) {
        String value = asString(arguments.get(key));
        if (!StringUtils.hasText(value)) {
            throw new McpException("validation", "Missing required argument: " + key);
        }
        return value;
    }

    private String requiredLength(Map<String, Object> arguments, String key, int min, int max) {
        String value = required(arguments, key);
        if (value.length() < min || value.length() > max) {
            throw new McpException("validation", "Argument " + key + " length must be between " + min + " and " + max);
        }
        return value;
    }

    private String optionalMaxLength(Map<String, Object> arguments, String key, int max) {
        String value = asString(arguments.get(key));
        if (!StringUtils.hasText(value)) {
            return null;
        }
        if (value.length() > max) {
            throw new McpException("validation", "Argument " + key + " length must be <= " + max);
        }
        return value;
    }

    private int requiredInt(Map<String, Object> arguments, String key) {
        Object value = arguments.get(key);
        if (value instanceof Number number) {
            int parsed = number.intValue();
            if (parsed < 1) {
                throw new McpException("validation", key + " must be >= 1");
            }
            return parsed;
        }
        throw new McpException("validation", "Missing required integer argument: " + key);
    }

    private int intInRange(Map<String, Object> arguments, String key, int defaultValue, int min, int max) {
        Object value = arguments.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number number) {
            int parsed = number.intValue();
            if (parsed < min || parsed > max) {
                throw new McpException("validation", key + " must be between " + min + " and " + max);
            }
            return parsed;
        }
        throw new McpException("validation", key + " must be an integer");
    }

    private String enumOrDefault(Map<String, Object> arguments, String key, List<String> allowed, String defaultValue) {
        String value = stringOrDefault(arguments, key, defaultValue);
        if (!allowed.contains(value)) {
            throw new McpException("validation", key + " must be one of " + allowed);
        }
        return value;
    }

    private boolean boolOrDefault(Map<String, Object> arguments, String key, boolean defaultValue) {
        Object value = arguments.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        throw new McpException("validation", key + " must be boolean");
    }

    private String stringOrDefault(Map<String, Object> arguments, String key, String defaultValue) {
        String value = asString(arguments.get(key));
        return StringUtils.hasText(value) ? value : defaultValue;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object value) {
        if (value instanceof Map<?, ?> map) {
            return (Map<String, Object>) map;
        }
        return Map.of();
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
