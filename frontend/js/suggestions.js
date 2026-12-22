const SUGGESTIONS = [
    "Qual é a stack do João?",
    "Quais projetos o João já fez?",
    "Como posso contatar o João?",
    "O que o João está estudando?",
    "Quais são os tipos de vagas de empregos que o João está procurando?",
    "O João já tem experiêcia na área da tecnologia?",
    "Quais empresas o João já trabalhou?"
];

const chips = document.getElementById("chips");
const asked = new Set();

function clearChips() {
    chips.innerHTML = "";
}

function showChips(onPick) {
    clearChips();
    const pending = SUGGESTIONS
        .filter(function (s) { return !asked.has(s); })
        .slice(0, 3);

    pending.forEach(function (s) {
        const button = document.createElement("button");
        button.type = "button";
        button.textContent = s;
        button.addEventListener("click", function () { onPick(s); });
        chips.appendChild(button);
    });
}