package com.smartaps.smartchat.web;

import com.smartaps.smartchat.domain.Client;
import com.smartaps.smartchat.domain.Offre;
import com.smartaps.smartchat.domain.Souscription;
import com.smartaps.smartchat.repository.ClientRepository;
import com.smartaps.smartchat.repository.OffreRepository;
import com.smartaps.smartchat.repository.SouscriptionRepository;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Calendar;
import java.util.Date;
import java.util.List;

@RestController
@RequestMapping("/api/admin/souscriptions")
public class SouscriptionController {
    private final SouscriptionRepository souscriptions;
    private final ClientRepository clients;
    private final OffreRepository offres;

    public SouscriptionController(SouscriptionRepository souscriptions, ClientRepository clients, OffreRepository offres) {
        this.souscriptions = souscriptions;
        this.clients = clients;
        this.offres = offres;
    }

    @GetMapping
    @Transactional
    public List<SouscriptionView> list() {
        return souscriptions.findAll().stream().map(this::view).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public SouscriptionView create(@RequestBody SouscriptionInput input) {
        if (input.clientId() == null || input.offreId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Client et offre requis.");
        }
        Client client = clients.findById(input.clientId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Client introuvable."));
        Offre offre = offres.findById(input.offreId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offre introuvable."));
        if (!"ACTIVE".equalsIgnoreCase(offre.getStatut())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette offre n'est plus disponible.");
        }
        if (souscriptions.existsByClient_IdClientAndStatutIgnoreCase(client.getIdClient(), "ACTIVE")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ce client a déjà une souscription active.");
        }
        Date start = input.dateDebut() == null ? new Date() : input.dateDebut();
        Calendar end = Calendar.getInstance();
        end.setTime(start);
        end.add(Calendar.DAY_OF_MONTH, offre.getDureeJours());
        Souscription subscription = Souscription.builder().client(client).offre(offre).dateDebut(start)
                .dateFin(end.getTime()).statut("ACTIVE").build();
        client.setServiceActif(true);
        client.setStatut("ACTIF");
        clients.save(client);
        return view(souscriptions.save(subscription));
    }

    @PatchMapping("/{id}/statut")
    @Transactional
    public SouscriptionView setStatus(@PathVariable Long id, @RequestBody StatusInput input) {
        Souscription subscription = souscriptions.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        String status = input.statut() == null ? "" : input.statut().trim().toUpperCase();
        if (!List.of("ACTIVE", "SUSPENDUE", "TERMINEE").contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Statut invalide.");
        }
        if ("ACTIVE".equals(status)) {
            if ("TERMINEE".equalsIgnoreCase(subscription.getStatut())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Une souscription terminée ne peut pas être réactivée.");
            }
            if (!"ACTIVE".equalsIgnoreCase(subscription.getStatut()) &&
                    souscriptions.existsByClient_IdClientAndStatutIgnoreCase(subscription.getClient().getIdClient(), "ACTIVE")) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Ce client a déjà une souscription active.");
            }
            subscription.getClient().setServiceActif(true);
            subscription.getClient().setStatut("ACTIF");
        }
        subscription.setStatut(status);
        return view(souscriptions.save(subscription));
    }

    private SouscriptionView view(Souscription item) {
        Client client = item.getClient();
        Offre offre = item.getOffre();
        return new SouscriptionView(item.getIdSouscription(), client.getIdClient(),
                (client.getPrenom() + " " + client.getNom()).trim(), client.getTelephone(),
                offre.getIdOffre(), offre.getNom(), offre.getPrix(), offre.getDureeJours(),
                item.getDateDebut(), item.getDateFin(), item.getStatut());
    }

    public record SouscriptionInput(Long clientId, Long offreId, Date dateDebut) {}
    public record StatusInput(String statut) {}
    public record SouscriptionView(Long idSouscription, Long clientId, String client, String telephone,
                                   Long offreId, String offre, Double prix, Integer dureeJours,
                                   Date dateDebut, Date dateFin, String statut) {}
}
