const API_BASE_URL = "https://assistente-pessoal-k3dk.onrender.com";

async function askApi(text) {
    const response = await fetch(`${API_BASE_URL}/api/chat`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ message: text })
    });
    const data = await response.json().catch(() => ({}));
    if (!response.ok) {
        throw new Error(data.reply || `HTTP ${response.status}`);
    }
    return data.reply;
}