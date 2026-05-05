package org.fmazmz.githubagent.github;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GitHubOpsServiceTest {

    @Mock
    private GitHubApiService gitHubApiService;

    @Test
    void createRepositoryBuildsExpectedPayload() {
        GitHubOpsService gitHubOpsService = new GitHubOpsService(gitHubApiService, true, true);
        when(gitHubApiService.createRepository(org.mockito.ArgumentMatchers.anyMap())).thenReturn(Map.of("id", 1));

        gitHubOpsService.createRepository(Map.of(
                "name", "demo-repo",
                "private", false,
                "description", "Demo repository",
                "hasWiki", true
        ));

        ArgumentCaptor<Map<String, Object>> payloadCaptor = ArgumentCaptor.forClass(Map.class);
        verify(gitHubApiService).createRepository(payloadCaptor.capture());

        Map<String, Object> payload = payloadCaptor.getValue();
        assertThat(payload.get("name")).isEqualTo("demo-repo");
        assertThat(payload.get("private")).isEqualTo(false);
        assertThat(payload.get("description")).isEqualTo("Demo repository");
        assertThat(payload.get("has_wiki")).isEqualTo(true);
        assertThat(payload.get("auto_init")).isEqualTo(true);
    }
}
