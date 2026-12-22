package com.example.portfolioassistente.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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

    private static final Logger log = LoggerFactory.getLogger(GithubService.class);
    private static final String RAW = "application/vnd.github.raw+json";
    private static final int MAX_PROFILE_CHARS = 6000;
    private static final int MAX_README_CHARS = 2000;

    private final RestClient restClient;
    private final String user;
    private final String profileRepo;
    private final String portfolioRepo;
    private final String profileDocPath;
    private final Set<String> excludedRepos;
    private final int maxRepos;
    private final String obsidianContextFile;
    private final int obsidianMaxChars;
    private final ExecutorService repoExecutor = Executors.newFixedThreadPool(8);

    public GithubService(@Value("${app.github.user}") String user,
                         @Value("${app.github.profile-repo:}") String profileRepo,
                         @Value("${app.github.portfolio-repo:portfolio-assistente}") String portfolioRepo,
                         @Value("${app.github.profile-doc-path:docs/perfil-assistente.md}") String profileDocPath,
                         @Value("${app.github.excluded-repos:}") List<String> excludedRepos,
                         @Value("${app.github.max-repos:15}") int maxRepos,
                         @Value("${app.github.token:}") String token,
                         @Value("${app.obsidian.context-file:}") String obsidianContextFile,
                         @Value("${app.obsidian.max-chars:3500}") int obsidianMaxChars) {
        this.user = user;
        this.profileRepo = (profileRepo == null || profileRepo.isBlank()) ? user : profileRepo;
        this.portfolioRepo = (portfolioRepo == null || portfolioRepo.isBlank()) ? "portfolio-assistente" : portfolioRepo;
        this.profileDocPath = (profileDocPath == null || profileDocPath.isBlank())
                ? "docs/perfil-assistente.md"
                : profileDocPath;
        this.maxRepos = maxRepos;
        this.excludedRepos = excludedRepos.stream()
                .map(String::trim)
                .map(String::toLowerCase)
                .collect(Collectors.toSet());
        this.obsidianContextFile = obsidianContextFile;
        this.obsidianMaxChars = obsidianMaxChars;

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
        String obsidianProfile = loadProfileContext();
        String perfil = clip(MarkdownCleaner.clean(fetchReadme(profileRepo)), MAX_PROFILE_CHARS);

        Repo[] repos = restClient.get()
                .uri("/users/{user}/repos?per_page=100&type=owner&sort=updated", user)
                .retrieve()
                .body(Repo[].class);

        List<Repo> visiveis = Arrays.stream(repos == null ? new Repo[0] : repos)
                .filter(r -> !r.fork())
                .filter(r -> !r.name().equalsIgnoreCase(profileRepo))
                .filter(r -> !excludedRepos.contains(r.name().toLowerCase()))
                .limit(maxRepos)
                .toList();

        StringBuilder sb = new StringBuilder();
        if (!obsidianProfile.isBlank()) {
            sb.append("=== PERFIL ATUALIZADO (OBSIDIAN / GITHUB) ===\n\n");
            sb.append(obsidianProfile).append("\n\n");
        }
        sb.append("=== SOBRE O DESENVOLVEDOR (README DO PERFIL NO GITHUB) ===\n\n");
        sb.append(perfil.isBlank() ? "Perfil sem README." : perfil).append("\n\n");
        sb.append("=== REPOSITÓRIOS PÚBLICOS NO GITHUB ===\n");

        List<CompletableFuture<String>> futures = visiveis.stream()
                .map(r -> CompletableFuture.supplyAsync(() -> describeRepo(r), repoExecutor))
                .toList();
        for (CompletableFuture<String> f : futures) {
            sb.append(f.join());
        }

        return sb.toString();
    }

    private String loadProfileContext() {
        String remoteProfile = fetchRepoFile(portfolioRepo, profileDocPath);
        if (remoteProfile != null && !remoteProfile.isBlank()) {
            String clipped = clip(MarkdownCleaner.clean(remoteProfile), obsidianMaxChars);
            log.info("Perfil carregado do GitHub ({}/{}, {} caracteres)",
                    portfolioRepo, profileDocPath, clipped.length());
            return clipped;
        }
        return loadObsidianProfile();
    }

    private String fetchRepoFile(String repo, String path) {
        try {
            return restClient.get()
                    .uri("/repos/{user}/{repo}/contents/{path}", user, repo, path)
                    .header("Accept", RAW)
                    .retrieve()
                    .body(String.class);
        } catch (HttpClientErrorException.NotFound e) {
            log.warn("Arquivo não encontrado no GitHub: {}/{}/{}", user, repo, path);
            return null;
        } catch (Exception e) {
            log.warn("Falha ao buscar {}/{}/{} no GitHub: {}", user, repo, path, e.getMessage());
            return null;
        }
    }

    private String loadObsidianProfile() {
        if (obsidianContextFile == null || obsidianContextFile.isBlank()) {
            log.info("Caminho local do Obsidian não configurado; seguindo sem fallback local.");
            return "";
        }
        try {
            Path path = Path.of(obsidianContextFile);
            if (!Files.isRegularFile(path)) {
                log.warn("Arquivo do Obsidian não encontrado: {}", obsidianContextFile);
                return "";
            }
            String raw = Files.readString(path, StandardCharsets.UTF_8);
            String clipped = clip(MarkdownCleaner.clean(raw), obsidianMaxChars);
            log.info("Obsidian carregado localmente de {} ({} caracteres)", path, clipped.length());
            return clipped;
        } catch (Exception e) {
            log.warn("Falha ao ler arquivo do Obsidian em {}: {}", obsidianContextFile, e.getMessage());
            return "";
        }
    }

    private String describeRepo(Repo repo) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n--- Projeto: ").append(repo.name()).append(" ---\n");
        sb.append("Link: ").append(repo.htmlUrl()).append("\n");
        sb.append("Descrição: ").append(repo.description() == null ? "sem descrição" : repo.description()).append("\n");
        sb.append("Linguagem principal: ").append(repo.language() == null ? "não informada" : repo.language()).append("\n");
        sb.append("Última atualização: ").append(repo.updatedAt()).append("\n");

        try {
            String readme = clip(MarkdownCleaner.clean(fetchReadme(repo.name())), MAX_README_CHARS);
            if (readme.isBlank()) {
                sb.append("README: este repositório não tem README.\n");
            } else {
                sb.append("README:\n").append(readme).append("\n");
            }
        } catch (Exception e) {
            log.warn("Falha ao carregar README do repositório {}", repo.name(), e);
            sb.append("README: indisponível no momento.\n");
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

    @PreDestroy
    public void shutdownExecutor() {
        repoExecutor.shutdown();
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