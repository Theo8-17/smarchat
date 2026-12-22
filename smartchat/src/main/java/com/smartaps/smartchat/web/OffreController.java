package com.smartaps.smartchat.web;

import com.smartaps.smartchat.domain.Offre;
import com.smartaps.smartchat.repository.OffreRepository;
import com.smartaps.smartchat.repository.SouscriptionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Date;
import java.util.List;

@RestController
@RequestMapping("/api/admin/offres")
public class OffreController {
    private final OffreRepository offres;
    private final SouscriptionRepository souscriptions;

    public OffreController(OffreRepository offres, SouscriptionRepository souscriptions) {
        this.offres = offres;
        this.souscriptions = souscriptions;
    }

    @GetMapping
    public List<Offre> list() { return offres.findAll(); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Offre create(@RequestBody OffreInput input) {
        validate(input);
        if (offres.existsByNomIgnoreCase(input.nom().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Une offre porte déjà ce nom.");
        }
        return offres.save(Offre.builder().nom(input.nom().trim()).description(input.description().trim())
                .prix(input.prix()).dureeJours(input.dureeJours()).statut("ACTIVE").dateCreation(new Date()).build());
    }

    @PutMapping("/{id}")
    public Offre update(@PathVariable Long id, @RequestBody OffreInput input) {
        validate(input);
        Offre offre = offres.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (offres.existsByNomIgnoreCaseAndIdOffreNot(input.nom().trim(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Une offre porte déjà ce nom.");
        }
        offre.setNom(input.nom().trim());
        offre.setDescription(input.description().trim());
        offre.setPrix(input.prix());
        offre.setDureeJours(input.dureeJours());
        return offres.save(offre);
    }

    @PatchMapping("/{id}/statut")
    public Offre setStatus(@PathVariable Long id, @RequestBody StatusInput input) {
        Offre offre = offres.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!List.of("ACTIVE", "INACTIVE").contains(input.statut())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Statut invalide.");
        }
        offre.setStatut(input.statut());
        return offres.save(offre);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        if (!offres.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        if (souscriptions.existsByOffre_IdOffre(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette offre a déjà été souscrite. Désactivez-la plutôt que de la supprimer.");
        }
        offres.deleteById(id);
    }

    private void validate(OffreInput input) {
        if (input.nom() == null || input.nom().isBlank() || input.description() == null
                || input.prix() == null || input.prix() < 0 || input.dureeJours() == null || input.dureeJours() < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nom, prix valide, durée et description sont requis.");
        }
    }

    public record OffreInput(String nom, String description, Double prix, Integer dureeJours) {}
    public record StatusInput(String statut) {}
}
