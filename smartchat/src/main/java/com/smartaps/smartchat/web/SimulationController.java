package com.smartaps.smartchat.web;

import com.smartaps.smartchat.domain.Canal;
import com.smartaps.smartchat.domain.Client;
import com.smartaps.smartchat.domain.Message;
import com.smartaps.smartchat.repository.ClientRepository;
import com.smartaps.smartchat.repository.MessageRepository;
import com.smartaps.smartchat.service.MessageProcessingService;
import com.smartaps.smartchat.service.SessionService;
import com.smartaps.smartchat.service.OtpService;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Date;
import java.util.List;

@RestController
@RequestMapping("/api/admin/simulation")
public class SimulationController {
    private final ClientRepository clients;
    private final MessageRepository messages;
    private final MessageProcessingService processing;
    private final SessionService sessions;
    private final OtpService otps;

    public SimulationController(ClientRepository clients, MessageRepository messages,
                                MessageProcessingService processing, SessionService sessions, OtpService otps) {
        this.clients = clients;
        this.messages = messages;
        this.processing = processing;
        this.sessions = sessions;
        this.otps = otps;
    }

    @GetMapping("/clients/{id}/messages")
    @Transactional
    public HistoryView history(@PathVariable Long id) {
        Client client = client(id);
        var session = sessions.obtenirSession(client, true);
        var history = messages.findByClientAndCanalOrderByDateEnvoiAscIdMessageAsc(client, "SIMULATION");
        String activeCode = session.getEtatCourant() != null && session.getEtatCourant().contains("OTP")
                ? otps.codeSimulationActif(client).orElse(null) : null;
        Long lastOtpId = history.stream().filter(m -> "OTP_SIMULATION".equals(m.getStatut()))
                .map(Message::getIdMessage).reduce((a, b) -> b).orElse(null);
        return new HistoryView(history.stream().map(m -> activeCode != null && m.getIdMessage().equals(lastOtpId)
                ? new MessageView(m.getIdMessage(), "Code de simulation : " + activeCode, m.getTypeMessage(), m.getDateEnvoi(), m.getStatut())
                : view(m)).toList(), attendCode(session.getEtatCourant()));
    }

    @PostMapping("/clients/{id}/messages")
    @Transactional
    public SimulationResult send(@PathVariable Long id, @RequestBody MessageInput input) {
        if (input.contenu() == null || input.contenu().isBlank() || input.contenu().length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le message doit contenir 1 à 500 caractères.");
        }
        Client client = client(id);
        var session = sessions.obtenirSession(client, true);
        String text = input.contenu().trim();
        String state = session.getEtatCourant() == null ? "" : session.getEtatCourant();
        boolean secret = (state.contains("PIN") || state.contains("OTP")) && !List.of("MENU", "ACCUEIL", "ANNULER", "0").contains(text.toUpperCase());
        Message incoming = messages.save(Message.builder().client(client).session(session)
                .contenu(secret ? "[Code masqué]" : text).canal("SIMULATION").typeMessage("ENTRANT")
                .statut("RECEIVED").dateEnvoi(new Date()).build());
        var result = processing.processIncomingMessage(client.getTelephone(), text, Canal.SIMULATION);
        Message outgoing = messages.save(Message.builder().client(client).session(session)
                .contenu(result.reponse()).canal("SIMULATION").typeMessage("SORTANT")
                .statut("SIMULE").dateEnvoi(new Date()).build());
        if (result.codeSimulation() != null) {
            messages.save(Message.builder().client(client).session(session).contenu("[OTP de simulation masqué]")
                    .canal("SIMULATION").typeMessage("SORTANT").statut("OTP_SIMULATION").dateEnvoi(new Date()).build());
        }
        return new SimulationResult(view(incoming), view(outgoing), result.codeSimulation(), attendCode(session.getEtatCourant()));
    }

    private boolean attendCode(String state) {
        return state != null && (state.contains("PIN") || state.contains("OTP"));
    }

    private Client client(Long id) {
        return clients.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Client introuvable."));
    }

    private MessageView view(Message m) {
        return new MessageView(m.getIdMessage(), m.getContenu(), m.getTypeMessage(), m.getDateEnvoi(), m.getStatut());
    }

    public record MessageInput(String contenu) {}
    public record MessageView(Long idMessage, String contenu, String typeMessage, Date dateEnvoi, String statut) {}
    public record HistoryView(List<MessageView> messages, boolean attendCode) {}
    public record SimulationResult(MessageView entrant, MessageView sortant, String codeSimulation, boolean attendCode) {}
}
