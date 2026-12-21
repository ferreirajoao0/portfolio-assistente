const API_URL = "http://localhost:8080/api/chat";

async function askApi(text) {
    const response = await fetch(API_URL, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ message: text })
    });
    const data = await response.json();
    return data.reply;
}