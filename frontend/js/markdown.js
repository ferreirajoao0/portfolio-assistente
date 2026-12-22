function renderMarkdown(text) {
    if (!text) return "";

    const escaped = text
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;");

    function inline(s) {
        const tokens = [];
        const stash = (html) => {
            const id = tokens.length;
            tokens.push(html);
            return `@@TOK${id}@@`;
        };

        let out = s.replace(/\[([^\]]+)\]\((https?:\/\/[^)\s]+)\)/g, (_, label, url) =>
            stash(`<a href="${url}" target="_blank" rel="noopener">${label}</a>`)
        );

        out = out.replace(/(^|[\s(])(https?:\/\/[^\s<)]+)/g, (_, prefix, url) => {
            const cleanUrl = url.replace(/[.,;:!?]+$/, "");
            const trailing = url.slice(cleanUrl.length);
            return prefix + stash(`<a href="${cleanUrl}" target="_blank" rel="noopener">${cleanUrl}</a>`) + trailing;
        });

        out = out.replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>");

        return out.replace(/@@TOK(\d+)@@/g, (_, idx) => tokens[Number(idx)]);
    }

    const out = [];
    let inList = false;

    escaped.split("\n").forEach(function (line) {
        const item = line.match(/^\s*(?:[-*]|\d+\.)\s+(.*)/);
        if (item) {
            if (!inList) { out.push("<ul>"); inList = true; }
            out.push("<li>" + inline(item[1]) + "</li>");
        } else {
            if (inList) { out.push("</ul>"); inList = false; }
            if (line.trim() !== "") out.push("<p>" + inline(line) + "</p>");
        }
    });
    if (inList) out.push("</ul>");

    return out.join("");
}