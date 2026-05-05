package org.fmazmz.githubagent.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.fmazmz.githubagent.bootstrap.ProjectBootstrapService;
import org.fmazmz.githubagent.github.GitHubApiService;
import org.fmazmz.githubagent.github.GitHubOpsService;
import org.fmazmz.githubagent.instructions.AgentInstructionService;
import org.fmazmz.githubagent.openai.OpenAiService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class McpControllerWebTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private GitHubApiService gitHubApiService;

    @Mock
    private GitHubOpsService gitHubOpsService;

    @Mock
    private AgentInstructionService agentInstructionService;

    @Mock
    private ProjectBootstrapService projectBootstrapService;

    @Mock
    private OpenAiService openAiService;

    @Test
    void toolsListIncludesRepositoryAndInstructionTools() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new McpController(
                gitHubApiService,
                gitHubOpsService,
                agentInstructionService,
                projectBootstrapService,
                openAiService
        )).build();

        Map<String, Object> payload = Map.of(
                "jsonrpc", "2.0",
                "id", 1,
                "method", "tools/list",
                "params", Map.of()
        );

        mockMvc.perform(post("/mcp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.tools[?(@.name=='create_repository')]").exists())
                .andExpect(jsonPath("$.result.tools[?(@.name=='create_agent_instruction')]").exists());
    }

    @Test
    void invalidCreateRepositoryRequestReturnsValidationErrorCategory() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new McpController(
                gitHubApiService,
                gitHubOpsService,
                agentInstructionService,
                projectBootstrapService,
                openAiService
        )).build();

        Map<String, Object> payload = Map.of(
                "jsonrpc", "2.0",
                "id", 2,
                "method", "tools/call",
                "params", Map.of(
                        "name", "create_repository",
                        "arguments", Map.of("description", "missing name")
                )
        );

        mockMvc.perform(post("/mcp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payload)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.error.code").value(-32602))
                .andExpect(jsonPath("$.error.data.category").value("validation"));
    }
}
