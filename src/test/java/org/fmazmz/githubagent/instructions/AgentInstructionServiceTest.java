package org.fmazmz.githubagent.instructions;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AgentInstructionServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void createAndFetchInstructionPersistsMarkdown() {
        AgentInstructionService service = new AgentInstructionService(tempDir.toString());

        Map<String, Object> created = service.createInstruction(
                "Planner Agent",
                "Plan implementation steps from issue context",
                List.of("Read issue", "Draft tasks"),
                List.of("Issue body"),
                List.of("Actionable checklist")
        );

        assertThat(created.get("id")).isNotNull();
        assertThat(created.get("path")).isNotNull();

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> listed = (List<Map<String, Object>>) (List<?>) service.listInstructions();
        assertThat(listed).isNotEmpty();

        String id = String.valueOf(created.get("id"));
        Map<String, Object> loaded = service.getInstruction(id);
        assertThat(String.valueOf(loaded.get("raw"))).contains("# Planner Agent");
        assertThat(String.valueOf(loaded.get("agentName"))).isEqualTo("Planner Agent");
    }
}
