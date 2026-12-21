package com.example.portfolioassistente.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

@Service
public class GithubService {

    private static final String RAW = "application/vnd.github.raw+json";
    private static final int MAX_PROFILE_CHARS = 6000;
    private static final int MAX_README_CHARS = 2000;

    private final RestClient restClient;
    private final String user;
    private final String profileRepo;
    private final Set<String> excludedRepos;
    private final int maxRepos;

    public GithubService(@Value("${app.github.user}") String user,
                         @Value("${app.github.profile-repo:}") String profileRepo,
                         @Value("${app.github.excluded-repos:}") List<String> excludedRepos,
                         @Value("${app.github.max-repos:15}") int maxRepos,
                         @Value("${app.github.token:}") String token) {
        this.user = user;
        this.profileRepo = (profileRepo == null || profileRepo.isBlank()) ? user : profileRepo;
        this.maxRepos = maxRepos;
        this.excludedRepos = excludedRepos.stream()
                .map(String::trim)
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(15));

        RestClient.Builder builder = RestClient.builder()
                .requestFactory(factory)
                .baseUrl("https://api.github.com")
                .defaultHeader("Accept", "application/vnd.github+json");
        if (token != null && !token.isBlank()) {
            builder.defaultHeader("Authorization", "Bearer " + token);
        }
        this.restClient = builder.build();
    }

    @Cacheable("obsidianFiles")
    public String fetchPortfolioContext() {
        String perfil = clip(MarkdownCleaner.clean(fetchReadme(profileRepo)), MAX_PROFILE_CHARS);

        Repo[] repos = restClient.get()
                .uri("/users/{user}/repos?per_page=100&type=owner&sort=updated", user)
                .retrieve()
                .body(Repo[].class);

        List<Repo> visiveis = Arrays.stream(repos == null ? new Repo[0] : repos)
                .filter(r -> !r.fork())
                .filter(r -> !r.name().equalsIgnoreCase(profileRepo))
                .filter(r -> !excludedRepos.contains(r.name().toLowerCase()))
                .limit(maxRepos) // a API já devolve os mais recentemente atualizados primeiro
                .toList();

        StringBuilder sb = new StringBuilder();
        sb.append("=== SOBRE O DESENVOLVEDOR (README DO PERFIL NO GITHUB) ===\n\n");
        sb.append(perfil.isBlank() ? "Perfil sem README." : perfil).append("\n\n");
        sb.append("=== REPOSITÓRIOS PÚBLICOS NO GITHUB ===\n");

        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<CompletableFuture<String>> futures = visiveis.stream()
                    .map(r -> CompletableFuture.supplyAsync(() -> describeRepo(r), pool))
                    .toList();
            for (CompletableFuture<String> f : futures) {
                sb.append(f.join());
            }
        } finally {
            pool.shutdown();
        }

        return sb.toString();
    }

    private String describeRepo(Repo repo) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n--- Projeto: ").append(repo.name()).append(" ---\n");
        sb.append("Link: ").append(repo.htmlUrl()).append("\n");
        sb.append("Descrição: ").append(repo.description() == null ? "sem descrição" : repo.description()).append("\n");
        sb.append("Linguagem principal: ").append(repo.language() == null ? "não informada" : repo.language()).append("\n");
        sb.append("Última atualização: ").append(repo.updatedAt()).append("\n");

        String readme = clip(MarkdownCleaner.clean(fetchReadme(repo.name())), MAX_README_CHARS);
        if (readme.isBlank()) {
            sb.append("README: este repositório não tem README.\n");
        } else {
            sb.append("README:\n").append(readme).append("\n");
        }
        return sb.toString();
    }

    private String fetchReadme(String repoName) {
        try {
            return restClient.get()
                    .uri("/repos/{user}/{repo}/readme", user, repoName)
                    .header("Accept", RAW)
                    .retrieve()
                    .body(String.class);
        } catch (HttpClientErrorException.NotFound e) {
            return null;
        }
    }

    private static String clip(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() > max ? text.substring(0, max) + "\n[texto cortado]" : text;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Repo(String name,
                        String description,
                        String language,
                        boolean fork,
                        @JsonProperty("html_url") String htmlUrl,
                        @JsonProperty("updated_at") String updatedAt) {
    }
}