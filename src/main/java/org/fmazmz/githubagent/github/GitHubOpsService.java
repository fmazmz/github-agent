package org.fmazmz.githubagent.github;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class GitHubOpsService {

    private final GitHubApiService gitHubApiService;
    private final boolean defaultPrivateRepo;
    private final boolean defaultAutoInitRepo;

    public GitHubOpsService(
            GitHubApiService gitHubApiService,
            @Value("${github.default-private-repo:true}") boolean defaultPrivateRepo,
            @Value("${github.default-auto-init:true}") boolean defaultAutoInitRepo
    ) {
        this.gitHubApiService = gitHubApiService;
        this.defaultPrivateRepo = defaultPrivateRepo;
        this.defaultAutoInitRepo = defaultAutoInitRepo;
    }

    public Object createRepository(Map<String, Object> arguments) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("name", arguments.get("name"));
        payload.put("description", arguments.get("description"));
        payload.put("homepage", arguments.get("homepage"));
        payload.put("private", arguments.getOrDefault("private", defaultPrivateRepo));
        payload.put("auto_init", arguments.getOrDefault("autoInit", defaultAutoInitRepo));
        payload.put("has_issues", arguments.getOrDefault("hasIssues", true));
        payload.put("has_projects", arguments.getOrDefault("hasProjects", true));
        payload.put("has_wiki", arguments.getOrDefault("hasWiki", false));
        payload.put("gitignore_template", arguments.get("gitignoreTemplate"));
        payload.put("license_template", arguments.get("licenseTemplate"));

        payload.entrySet().removeIf(entry -> entry.getValue() == null);
        return gitHubApiService.createRepository(payload);
    }
}
