package com.smartaps.smartchat.service;

import com.smartaps.smartchat.domain.Session;
import com.smartaps.smartchat.domain.Client;
import com.smartaps.smartchat.repository.SessionRepository;
import org.springframework.stereotype.Service;
import java.util.Date;
import java.util.Optional;

@Service
public class SessionService {

    private final SessionRepository sessionRepository;
    // Définition de la durée de session (15 minutes) [1]
    private static final long SESSION_DURATION = 15 * 60 * 1000;

    public SessionService(SessionRepository sessionRepository) {
        this.sessionRepository = sessionRepository;
    }

    /**
     * Récupère la session active ou en crée une nouvelle si aucune n'existe
     * ou si la session actuelle est expirée.
     */
    public Session obtenirSession(Client client) {
        return obtenirSession(client, false);
    }

    public Session obtenirSession(Client client, boolean simulation) {
        // 1. Chercher une session marquée comme active en base [2]
        Optional<Session> sessionOpt = sessionRepository.findActiveForChannel(client, simulation);

        if (sessionOpt.isPresent()) {
            Session session = sessionOpt.get();

            // 2. VERIFICATION D'EXPIRATION (Sécurité Fort Knox) [Conversation]
            // Si la date d'expiration est passée, on invalide la session
            if (session.getDateExpiration() != null && session.getDateExpiration().before(new Date())) {
                session.setActive(false);
                sessionRepository.save(session);
                // On vide l'Optional pour forcer la création d'une nouvelle session via
                // orElseGet
                sessionOpt = Optional.empty();
            }
        }

        // 3. Retourner la session valide ou en construire une neuve
        return sessionOpt.orElseGet(() -> {
            Date maintenant = new Date();
            Date expiration = new Date(maintenant.getTime() + SESSION_DURATION);

            return sessionRepository.save(
                    Session.builder()
                            .client(client)
                            .active(true)
                            .simulation(simulation)
                            .etatCourant("ACCUEIL") // État initial du scénario [3]
                            .dateCreation(maintenant)
                            .dateExpiration(expiration)
                            .build());
        });
    }

    /**
     * Fait progresser l'automate et rafraîchit l'expiration (Expiration glissante)
     */
    public void changerEtat(Session session, String nouvelEtat) {
        session.setEtatCourant(nouvelEtat);
        // On repousse l'expiration de 15 minutes à chaque interaction [Conversation]
        session.setDateExpiration(new Date(System.currentTimeMillis() + SESSION_DURATION));
        sessionRepository.save(session);
    }

    public void sauvegarder(Session session) {
        sessionRepository.save(session);
    }
}
