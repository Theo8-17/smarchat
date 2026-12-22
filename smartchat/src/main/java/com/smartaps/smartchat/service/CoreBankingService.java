package com.smartaps.smartchat.service;

import com.smartaps.smartchat.domain.Client;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class CoreBankingService {
    public record ClientBancaire(String coreBankingId, String prenom, String nom) {}

    public List<ClientBancaire> listerClientsBancaires() {
        return List.of(
                new ClientBancaire("CB-DEMO-001", "Awa", "Koné"),
                new ClientBancaire("CB-DEMO-002", "Moussa", "Traoré"),
                new ClientBancaire("CB-DEMO-003", "Fatou", "Diallo"));
    }
    // Simule l'appel à l'API bancaire pour fournir les soldes [2]
    public String recupererSolde(Client client) {
        // Ici on appellerait l'API réelle
        return "1 500 000 XOF";
    }

    public void effectuerTransfert(Client expediteur, String telephoneDestinataire, Double montant) {
        // Simulation de l'appel API vers le Core Banking [1, 2]
        System.out.println("LOG : Transfert de " + montant + " XOF effectué de "
                + expediteur.getTelephone() + " vers " + telephoneDestinataire);

        // Ici, vous pourriez plus tard déduire le montant du solde local si nécessaire
        // [2]
    }

    public String recupererMiniReleve(Client client) {
        return """
                1. 25/07 - Virement reçu : +50 000 XOF
                2. 23/07 - Paiement marchand : -15 000 XOF
                3. 20/07 - Retrait GAB : -10 000 XOF
                4. 18/07 - Dépôt espèces : +100 000 XOF
                5. 15/07 - Achat de crédit : -2 000 XOF
                """;
    }
}
