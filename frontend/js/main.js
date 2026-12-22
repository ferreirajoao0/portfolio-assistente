const msgs = document.getElementById("msgs");
const form = document.getElementById("f");
const input = document.getElementById("q");

let chatId = 0;

function addMessage(text, type) {
    const div = document.createElement("div");
    div.className = "m " + type;
    if (type === "bot") {
        div.innerHTML = renderMarkdown(text);
    } else {
        div.textContent = text;
    }
    msgs.appendChild(div);
    msgs.scrollTop = msgs.scrollHeight;
}

function showTyping() {
    const div = document.createElement("div");
    div.className = "m bot typing";
    div.innerHTML = "<span></span><span></span><span></span>";
    msgs.appendChild(div);
    msgs.scrollTop = msgs.scrollHeight;
    return div;
}

async function sendMessage(text) {
    text = text.trim();
    if (text === "") return;

    addMessage(text, "me");
    asked.add(text);
    input.value = "";
    clearChips();

    const myChat = chatId;
    const typing = showTyping();
    try {
        const reply = await askApi(text);
        if (myChat !== chatId) return;
        typing.remove();
        const repos = extractRepos(reply);
        addMessage(removeRepoLinks(reply), "bot");
        addCards(repos);
    } catch (error) {
        if (myChat !== chatId) return;
        typing.remove();
        addMessage("O assistente está indisponível no momento. Tente novamente em instantes.", "bot");
    }
    showChips(sendMessage);
}

form.addEventListener("submit", function (event) {
    event.preventDefault();
    sendMessage(input.value);
});

const GREETING = "Olá! Sou o assistente virtual do João. Posso falar sobre a stack, os projetos e como entrar em contato. O que você gostaria de saber?";

function newChat() {
    chatId++;
    msgs.innerHTML = "";
    asked.clear();
    addMessage(GREETING, "bot");
    showChips(sendMessage);
}

document.getElementById("new-chat").addEventListener("click", newChat);

newChat();