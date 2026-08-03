package com.smartaps.smartchat.web;

import com.smartaps.smartchat.dto.IncomingMessageRequest;
import com.smartaps.smartchat.service.MessageProcessingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/messages")
public class MessageController {

    private final MessageProcessingService messageProcessingService;

    public MessageController(MessageProcessingService messageProcessingService) {
        this.messageProcessingService = messageProcessingService;
    }

    /**
     * Endpoint pour recevoir les messages (Postman / Test local)
     * É
     * tape 6 de la Fiche de route
     */
    @PostMapping("/receive")
    public ResponseEntity<String> receiveMessage(@RequestBody IncomingMessageRequest request) {
        // On envoie le numéro de téléphone et le contenu au service de traitement
        messageProcessingService.processIncomingMessage(request.getTelephone(), request.getContenu());
        
        return ResponseEntity.ok("Message reçu et en cours de traitement...");
    }
}