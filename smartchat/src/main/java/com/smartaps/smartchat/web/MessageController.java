package com.smartaps.smartchat.web;

import com.smartaps.smartchat.domain.Canal;
import com.smartaps.smartchat.dto.IncomingMessageRequest;
import com.smartaps.smartchat.service.MessageProcessingService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/messages")
public class MessageController {

    private final MessageProcessingService messageProcessingService;

    @Value("${smartchat.canal-defaut:SIMULATION}")
    private Canal canalDefaut;

    public MessageController(
            MessageProcessingService messageProcessingService) {
        this.messageProcessingService = messageProcessingService;
    }

    @PostMapping("/receive")
    public ResponseEntity<String> receiveMessage(
            @RequestBody IncomingMessageRequest request) {

        Canal canal = request.getCanal() == null
                ? canalDefaut
                : request.getCanal();

        messageProcessingService.processIncomingMessage(
                request.getTelephone(),
                request.getContenu(),
                canal);

        return ResponseEntity.ok(
                "Message traité sur le canal : " + canal);
    }
}
