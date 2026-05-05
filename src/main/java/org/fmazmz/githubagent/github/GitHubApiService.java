package org.fmazmz.githubagent.github;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Service
public class GitHubApiService {

    private static final Logger log = LoggerFactory.getLogger(GitHubApiService.class);
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final GitHubTokenProvider tokenProvider;
    private final String baseUrl;

    public GitHubApiService(
            GitHubTokenProvider tokenProvider,
            @Value("${github.api-base-url:https://api.github.com}") String baseUrl
    ) {
        this.tokenProvider = tokenProvider;
        this.baseUrl = baseUrl;
    }

    public Object listIssues(String owner, String repo, String state, int perPage) {
        String safeState = StringUtils.hasText(state) ? state : "open";
        String url = "%s/repos/%s/%s/issues?state=%s&per_page=%d".formatted(
                baseUrl,
                encode(owner),
                encode(repo),
                encode(safeState),
                Math.max(1, Math.min(100, perPage))
        );
        return call("GET", url, null);
    }

    public Object getIssue(String owner, String repo, int issueNumber) {
        String url = "%s/repos/%s/%s/issues/%d".formatted(baseUrl, encode(owner), encode(repo), issueNumber);
        return call("GET", url, null);
    }

    public Object createIssue(String owner, String repo, Map<String, Object> payload) {
        String url = "%s/repos/%s/%s/issues".formatted(baseUrl, encode(owner), encode(repo));
        return call("POST", url, payload);
    }

    public Object createRepository(Map<String, Object> payload) {
        String url = "%s/user/repos".formatted(baseUrl);
        return call("POST", url, payload);
    }

    public Object listPullRequests(String owner, String repo, String state, int perPage) {
        String safeState = StringUtils.hasText(state) ? state : "open";
        String url = "%s/repos/%s/%s/pulls?state=%s&per_page=%d".formatted(
                baseUrl,
                encode(owner),
                encode(repo),
                encode(safeState),
                Math.max(1, Math.min(100, perPage))
        );
        return call("GET", url, null);
    }

    public Object createPullRequest(String owner, String repo, Map<String, Object> payload) {
        String url = "%s/repos/%s/%s/pulls".formatted(baseUrl, encode(owner), encode(repo));
        return call("POST", url, payload);
    }

    public Object upsertRepositoryFile(String owner, String repo, String path, Map<String, Object> payload) {
        String url = "%s/repos/%s/%s/contents/%s".formatted(baseUrl, encode(owner), encode(repo), encodePath(path));
        return call("PUT", url, payload);
    }

    public Object mergePullRequest(String owner, String repo, int pullNumber, Map<String, Object> payload) {
        String url = "%s/repos/%s/%s/pulls/%d/merge".formatted(baseUrl, encode(owner), encode(repo), pullNumber);
        return call("PUT", url, payload);
    }

    private Object call(String method, String url, Map<String, Object> body) {
        try {
            log.debug("GitHub API request method={} url={}", method, url);
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenProvider.getToken())
                    .header(HttpHeaders.ACCEPT, "application/vnd.github+json")
                    .header("X-GitHub-Api-Version", "2022-11-28");

            if (body != null) {
                builder.header(HttpHeaders.CONTENT_TYPE, "application/json");
            }

            HttpRequest request = builder.method(
                    method,
                    body == null
                            ? HttpRequest.BodyPublishers.noBody()
                            : HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body))
            ).build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            HttpStatusCode status = HttpStatusCode.valueOf(response.statusCode());
            log.debug("GitHub API response method={} url={} status={}", method, url, response.statusCode());
            if (status.is2xxSuccessful()) {
                if (!StringUtils.hasText(response.body())) {
                    return Map.of("status", "ok");
                }
                return objectMapper.readValue(response.body(), Object.class);
            }

            throw new ResponseStatusException(
                    HttpStatusCode.valueOf(response.statusCode()),
                    "GitHub API error: " + response.body()
            );
        } catch (IOException e) {
            log.error("GitHub API parse error method={} url={}", method, url, e);
            throw new ResponseStatusException(HttpStatusCode.valueOf(500), "Failed to parse GitHub response", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("GitHub API interrupted method={} url={}", method, url, e);
            throw new ResponseStatusException(HttpStatusCode.valueOf(500), "GitHub request interrupted", e);
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private String encodePath(String path) {
        return String.join("/", path.split("/")).replace(" ", "%20");
    }
}
