const GH_USER = "ferreirajoao0";

function extractRepos(text) {
    const regex = new RegExp("https://github\\.com/" + GH_USER + "/([\\w.-]+)", "gi");
    const repos = new Set();
    let match;
    while ((match = regex.exec(text)) !== null) {
        const name = match[1].replace(/\.$/, "");
        if (name.toLowerCase() !== GH_USER.toLowerCase()) {
            repos.add(name);
        }
    }
    return [...repos];
}

function removeRepoLinks(text) {
    const regex = new RegExp(
        "\\s*\\[([^\\]]+)\\]\\(https://github\\.com/" + GH_USER + "/[^)\\s]+\\)", "gi");
    return text.replace(regex, function (match, label) {
        const isGeneric = /^(repositório|repository|link|ver |github)/i.test(label.trim());
        return isGeneric ? "" : " " + label;
    });
}
function addCards(repos) {
    if (repos.length === 0) return;

    const grid = document.createElement("div");
    grid.className = "cards";

    repos.forEach(function (repo) {
        const card = document.createElement("a");
        card.className = "card";
        card.href = "https://github.com/" + GH_USER + "/" + repo;
        card.target = "_blank";
        card.rel = "noopener";

        const title = document.createElement("strong");
        title.textContent = repo.replace(/[-_]+/g, " ");

        const action = document.createElement("span");
        action.textContent = "Ver no GitHub ↗";

        card.appendChild(title);
        card.appendChild(action);
        grid.appendChild(card);
    });

    msgs.appendChild(grid);
    msgs.scrollTop = msgs.scrollHeight;
}