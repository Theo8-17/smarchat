package com.smartaps.smartchat.web;

import com.smartaps.smartchat.domain.Client;
import com.smartaps.smartchat.repository.ClientRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final ClientRepository clientRepository;

    public AdminController(ClientRepository clientRepository) {
        this.clientRepository = clientRepository;
    }

    @GetMapping("/clients")
    public Iterable<Client> getAllClients() {
        // Retourne la liste des clients pour le Dashboard [2]
        return clientRepository.findAll();
    }
}