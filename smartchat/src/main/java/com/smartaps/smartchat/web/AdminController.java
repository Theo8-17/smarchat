package com.smartaps.smartchat.web;

import com.smartaps.smartchat.domain.Client;
import com.smartaps.smartchat.domain.Message;
import com.smartaps.smartchat.repository.ClientRepository;
import com.smartaps.smartchat.repository.MessageRepository;
import com.smartaps.smartchat.repository.OffreRepository;
import com.smartaps.smartchat.repository.SouscriptionRepository;
import com.smartaps.smartchat.service.CoreBankingService;
import com.smartaps.smartchat.service.TwilioContactService;
import com.smartaps.smartchat.service.TwilioMessageSyncService;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Date;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final ClientRepository clients;
    private final MessageRepository messages;
    private final OffreRepository offres;
    private final SouscriptionRepository souscriptions;
    private final CoreBankingService coreBanking;
    private final TwilioContactService twilioContacts;
    private final TwilioMessageSyncService twilioMessages;
    private final PasswordEncoder passwords;

    public AdminController(ClientRepository clients, MessageRepository messages,
                           OffreRepository offres, SouscriptionRepository souscriptions,
                           CoreBankingService coreBanking, TwilioContactService twilioContacts,
                           TwilioMessageSyncService twilioMessages, PasswordEncoder passwords) {
        this.clients = clients;
        this.messages = messages;
        this.offres = offres;
        this.souscriptions = souscriptions;
        this.coreBanking = coreBanking;
        this.twilioContacts = twilioContacts;
        this.twilioMessages = twilioMessages;
        this.passwords = passwords;
    }

    @GetMapping("/me")
    public AdminUser me(Authentication authentication) {
        return new AdminUser(authentication.getName());
    }

    @GetMapping("/dashboard")
    public Dashboard dashboard() {
        return new Dashboard(clients.count(), souscriptions.countByStatutIgnoreCase("ACTIVE"),
                messages.count(), offres.count());
    }

    @GetMapping("/clients")
    public List<ClientView> getAllClients() {
        return ((List<Client>) clients.findAll()).stream().map(this::clientView).toList();
    }

    @GetMapping("/core-banking/clients")
    public List<CoreBankingService.ClientBancaire> bankClients() {
        var result = new java.util.LinkedHashMap<String, CoreBankingService.ClientBancaire>();
        clients.findAll().forEach(c -> result.put(c.getCoreBankingId(),
                new CoreBankingService.ClientBancaire(c.getCoreBankingId(), c.getPrenom(), c.getNom())));
        coreBanking.listerClientsBancaires().forEach(c -> result.putIfAbsent(c.coreBankingId(), c));
        return List.copyOf(result.values());
    }

    @PostMapping("/clients")
    @ResponseStatus(HttpStatus.CREATED)
    public ClientView createClient(@RequestBody ClientInput input) {
        validateClient(input);
        if (input.pin() != null && !input.pin().matches("[0-9]{4,6}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le PIN doit contenir 4 à 6 chiffres.");
        }
        String telephone = TwilioContactService.normaliser(input.telephone());
        if (clients.findByTelephone(telephone).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ce numéro est déjà enregistré.");
        }
        if (clients.findByCoreBankingId(input.coreBankingId().trim()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet identifiant bancaire existe déjà.");
        }
        Client client = Client.builder().coreBankingId(input.coreBankingId().trim())
                .pin(input.pin() == null ? null : passwords.encode(input.pin()))
                .nom(input.nom().trim()).prenom(input.prenom().trim()).telephone(telephone)
                .paysIso(pays(input.paysIso())).codePostal(input.codePostal())
                .smsBienvenueAutorise(Boolean.TRUE.equals(input.smsBienvenueAutorise()))
                .welcomeSmsStatut(Boolean.TRUE.equals(input.smsBienvenueAutorise()) ? "EN_ATTENTE" : "NON_AUTORISE")
                .serviceActif(input.serviceActif() == null || input.serviceActif())
                .statut(input.serviceActif() != null && !input.serviceActif() ? "INACTIF" : "ACTIF")
                .dateActivation(new Date()).build();
        return clientView(twilioContacts.synchroniser(clients.save(client)));
    }

    @PostMapping("/clients/{id}/synchroniser")
    public ClientView syncClient(@PathVariable Long id) {
        Client client = clients.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return clientView(twilioContacts.synchroniser(client));
    }

    @PutMapping("/clients/{id}")
    public ClientView updateClient(@PathVariable Long id, @RequestBody ClientInput input) {
        validateClient(input);
        Client client = clients.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String telephone = TwilioContactService.normaliser(input.telephone());
        clients.findByTelephone(telephone).filter(other -> !other.getIdClient().equals(id))
                .ifPresent(other -> { throw new ResponseStatusException(HttpStatus.CONFLICT, "Ce numéro est déjà enregistré."); });
        clients.findByCoreBankingId(input.coreBankingId().trim()).filter(other -> !other.getIdClient().equals(id))
                .ifPresent(other -> { throw new ResponseStatusException(HttpStatus.CONFLICT, "Cet identifiant bancaire existe déjà."); });
        client.setCoreBankingId(input.coreBankingId().trim());
        client.setNom(input.nom().trim());
        client.setPrenom(input.prenom().trim());
        if (!telephone.equals(client.getTelephone()) || !java.util.Objects.equals(client.getCodePostal(), input.codePostal())
                || !java.util.Objects.equals(client.getPaysIso(), pays(input.paysIso()))) client.setTwilioContactStatut(null);
        client.setTelephone(telephone);
        client.setPaysIso(pays(input.paysIso()));
        client.setCodePostal(input.codePostal());
        if (input.smsBienvenueAutorise() != null) client.setSmsBienvenueAutorise(input.smsBienvenueAutorise());
        if (input.serviceActif() != null) client.setServiceActif(input.serviceActif());
        client.setStatut(Boolean.TRUE.equals(client.getServiceActif()) ? "ACTIF" : "INACTIF");
        return clientView(twilioContacts.synchroniser(clients.save(client)));
    }

    @PatchMapping("/clients/{id}/service")
    public ClientView setClientService(@PathVariable Long id, @RequestBody ServiceInput input) {
        Client client = clients.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        client.setServiceActif(input.active());
        client.setStatut(input.active() ? "ACTIF" : "INACTIF");
        return clientView(clients.save(client));
    }

    @GetMapping("/messages")
    @Transactional
    public List<MessageView> getMessages() {
        return messages.findAllByOrderByDateEnvoiDesc().stream().map(message -> new MessageView(
                message.getIdMessage(), message.getClient() == null ? "Contact externe" :
                (message.getClient().getPrenom() + " " + message.getClient().getNom()).trim(),
                message.getClient() == null ? message.getTelephoneExterne() : message.getClient().getTelephone(),
                message.getContenu(), message.getTypeMessage(), message.getCanal(),
                message.getDateEnvoi(), message.getStatut())).toList();
    }

    @PostMapping("/messages/synchroniser")
    public SyncResult syncMessages() {
        try { return new SyncResult(twilioMessages.synchroniser()); }
        catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Synchronisation Twilio indisponible.");
        }
    }

    private String pays(String value) {
        return value == null || value.isBlank() ? "CI" : value.trim().toUpperCase(java.util.Locale.ROOT);
    }

    private void validateClient(ClientInput input) {
        if (input.nom() == null || input.nom().isBlank() || input.prenom() == null || input.prenom().isBlank()
                || input.telephone() == null || input.telephone().isBlank()
                || input.coreBankingId() == null || input.coreBankingId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tous les champs obligatoires doivent être remplis.");
        }
    }

    private ClientView clientView(Client client) {
        return new ClientView(client.getIdClient(), client.getCoreBankingId(), client.getNom(), client.getPrenom(),
                client.getTelephone(), Boolean.TRUE.equals(client.getServiceActif()), client.getDateActivation(), client.getStatut(),
                client.getPaysIso(), client.getCodePostal(), client.getSmsBienvenueAutorise(), client.getTwilioContactStatut(), client.getWelcomeSmsStatut());
    }

    public record AdminUser(String login) {}
    public record Dashboard(long clients, long souscriptionsActives, long messages, long offres) {}
    public record ClientInput(String coreBankingId, String nom, String prenom, String telephone, Boolean serviceActif,
                              String paysIso, String codePostal, Boolean smsBienvenueAutorise, String pin) {}
    public record ClientView(Long idClient, String coreBankingId, String nom, String prenom,
                             String telephone, boolean serviceActif, Date dateActivation, String statut,
                             String paysIso, String codePostal, Boolean smsBienvenueAutorise,
                             String twilioContactStatut, String welcomeSmsStatut) {}
    public record SyncResult(int messages) {}
    public record ServiceInput(boolean active) {}
    public record MessageView(Long idMessage, String client, String telephone, String contenu,
                              String typeMessage, String canal, Date dateEnvoi, String statut) {}
}
