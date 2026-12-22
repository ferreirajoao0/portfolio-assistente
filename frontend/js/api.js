const API_URL = "http://127.0.0.1:8080/api/chat";

async function askApi(text) {
    const response = await fetch(API_URL, {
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