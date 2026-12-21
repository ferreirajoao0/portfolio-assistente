const SUGGESTIONS = [
    "Qual é a sua stack?",
    "Quais projetos você já fez?",
    "Como posso te contatar?",
    "O que você está estudando?",
    "Que tipo de vaga você procura?"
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