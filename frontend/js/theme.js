function setTheme(theme) {
    document.documentElement.setAttribute("data-theme", theme);
    document.getElementById("theme").textContent = theme === "dark" ? "☀" : "☾";
    try {
        localStorage.setItem("theme", theme);
    } catch (e) {}
}

function initTheme() {
    let saved = null;
    try {
        saved = localStorage.getItem("theme");
    } catch (e) {}
    setTheme(saved === "light" ? "light" : "dark");
}

document.getElementById("theme").addEventListener("click", function () {
    const current = document.documentElement.getAttribute("data-theme");
    setTheme(current === "dark" ? "light" : "dark");
});

initTheme();