package com.example.portfolioassistente.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.example.portfolioassistente.dto.ChatRequestDTO;
import com.example.portfolioassistente.dto.ChatResponseDTO;
import com.example.portfolioassistente.service.GeminiService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/chat")
@CrossOrigin(origins = "${app.cors.allowed-origins}")
public class ChatController {

    private static final int MAX_MESSAGE_LENGTH = 500;
    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final GeminiService geminiService;

    public ChatController(GeminiService geminiService) {
        this.geminiService = geminiService;
    }

    @PostMapping
    public ResponseEntity<ChatResponseDTO> chatWithPortfolio(@RequestBody ChatRequestDTO request) {
        String message = request.message();

        if (message == null || message.isBlank() || message.length() > MAX_MESSAGE_LENGTH) {
            return ResponseEntity.badRequest()
                    .body(new ChatResponseDTO("Envie uma pergunta com até " + MAX_MESSAGE_LENGTH + " caracteres."));
        }

        try {
            String aiReply = geminiService.generateResponse(message);
            return ResponseEntity.ok(new ChatResponseDTO(aiReply));
        } catch (Exception e) {
            log.error("Falha ao gerar resposta", e);
            return ResponseEntity.status(503)
                    .body(new ChatResponseDTO("O assistente está indisponível no momento. Tente novamente mais tarde."));
        }
    }
}