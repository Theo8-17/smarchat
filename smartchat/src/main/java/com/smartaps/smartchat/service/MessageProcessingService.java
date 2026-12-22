package com.smartaps.smartchat.service;

import com.smartaps.smartchat.domain.Canal;
import com.smartaps.smartchat.domain.Client;
import com.smartaps.smartchat.domain.Session;
import com.smartaps.smartchat.repository.ClientRepository;
import org.springframework.stereotype.Service;

@Service
public class MessageProcessingService {

    private final AuthService authService;
    private final SessionService sessionService;
    private final NotificationService notificationService;
    private final ClientRepository clientRepository;
    private final CoreBankingService coreBankingService;
    private final OtpService otpService;
    private final CommandService commandService;

    public MessageProcessingService(
            AuthService authService,
            SessionService sessionService,
            NotificationService notificationService,
            ClientRepository clientRepository,
            CoreBankingService coreBankingService,
            OtpService otpService,
            CommandService commandService) {

        this.authService = authService;
        this.sessionService = sessionService;
        this.notificationService = notificationService;
        this.clientRepository = clientRepository;
        this.coreBankingService = coreBankingService;
        this.otpService = otpService;
        this.commandService = commandService;
    }

    public record Resultat(String reponse, String codeSimulation) {}

    public Resultat processIncomingMessage(
            String fromMobile,
            String rawBody,
            Canal canal) {
        return processIncomingMessage(fromMobile, rawBody, canal, null);
    }

    public Resultat processIncomingMessage(String fromMobile, String rawBody, Canal canal, String numeroTwilio) {

        String telephone = fromMobile == null ? "" : fromMobile.trim();
        String message = rawBody == null ? "" : rawBody.trim();
        String messageNormalise = message.toUpperCase();

        if (canal == null) {
            canal = Canal.SIMULATION;
        }
        boolean simulation = canal == Canal.SIMULATION;
        String codeSimulation = null;

        Client client = clientRepository.findByTelephone(telephone).orElse(null);

        if (client == null) {
            String reponse = "Votre numéro n'est pas reconnu par SmartChat Bank. "
                    + "Veuillez contacter votre agence pour activer le service.";
            notificationService.envoyerReponse(telephone, reponse, canal, numeroTwilio);
            return new Resultat(reponse, null);
        }

        Session session = sessionService.obtenirSession(client, simulation);

        String etat = session.getEtatCourant();
        String response;

        /*
         * Commandes globales
         */
        if (messageNormalise.equals("MENU")
                || messageNormalise.equals("ACCUEIL")
                || messageNormalise.equals("0")) {

            reinitialiserOperation(session);
            sessionService.changerEtat(session, "ACCUEIL");

            response = afficherMenu();

        } else if (messageNormalise.equals("ANNULER")) {

            reinitialiserOperation(session);
            sessionService.changerEtat(session, "ACCUEIL");

            response = "Opération annulée.\n\n" + afficherMenu();

        } else {

            response = switch (etat) {

                /*
                 * MENU PRINCIPAL
                 */
                case "ACCUEIL" -> traiterMenuAccueil(session, messageNormalise);

                /*
                 * CONSULTATION DU SOLDE
                 */
                case "ATTENTE_PIN_SOLDE" -> {

                    if (authService.verifierPin(client, message)) {

                        String codeOtp = otpService.genererOTP(client, simulation);
                        if (simulation) codeSimulation = codeOtp;

                        if (!simulation && !notificationService.envoyerCodeSecurite(telephone, codeOtp, canal, numeroTwilio)) {
                            otpService.invaliderCodes(client);
                            yield "Impossible d’envoyer le code de sécurité. Veuillez réessayer.";
                        }

                        sessionService.changerEtat(
                                session,
                                "ATTENTE_OTP_SOLDE");

                        yield """
                                PIN correct.
                                Un code de sécurité vous a été envoyé.
                                Veuillez saisir le code OTP :
                                """;

                    } else {
                        yield """
                                PIN incorrect.
                                Veuillez réessayer ou tapez ANNULER.
                                """;
                    }
                }

                case "ATTENTE_OTP_SOLDE" -> {

                    if (otpService.validerOTP(client, message, simulation)) {

                        String solde = coreBankingService.recupererSolde(client);

                        sessionService.changerEtat(session, "ACCUEIL");

                        yield "Consultation réussie.\n"
                                + "Votre solde est de : "
                                + solde
                                + "\n\nTapez MENU pour afficher les services.";

                    } else {
                        yield """
                                Code OTP incorrect ou expiré.
                                Veuillez réessayer ou tapez ANNULER.
                                """;
                    }
                }

                /*
                 * CONSULTATION DU MINI-RELEVÉ
                 */
                case "ATTENTE_PIN_RELEVE" -> {

                    if (authService.verifierPin(client, message)) {

                        String codeOtp = otpService.genererOTP(client, simulation);
                        if (simulation) codeSimulation = codeOtp;

                        if (!simulation && !notificationService.envoyerCodeSecurite(telephone, codeOtp, canal, numeroTwilio)) {
                            otpService.invaliderCodes(client);
                            yield "Impossible d’envoyer le code de sécurité. Veuillez réessayer.";
                        }

                        sessionService.changerEtat(
                                session,
                                "ATTENTE_OTP_RELEVE");

                        yield """
                                PIN correct.
                                Un code de sécurité vous a été envoyé.
                                Saisissez le code OTP pour afficher votre mini-relevé :
                                """;

                    } else {
                        yield """
                                PIN incorrect.
                                Veuillez réessayer ou tapez ANNULER.
                                """;
                    }
                }

                case "ATTENTE_OTP_RELEVE" -> {

                    if (otpService.validerOTP(client, message, simulation)) {

                        String miniReleve = coreBankingService.recupererMiniReleve(client);

                        sessionService.changerEtat(session, "ACCUEIL");

                        yield "Votre mini-relevé :\n\n"
                                + miniReleve
                                + "\n\nTapez MENU pour afficher les services.";

                    } else {
                        yield """
                                Code OTP incorrect ou expiré.
                                Veuillez réessayer ou tapez ANNULER.
                                """;
                    }
                }

                /*
                 * TRANSFERT : SAISIE DU MONTANT
                 */
                case "ATTENTE_MONTANT" -> {

                    if (commandService.estUnMontantValide(message)) {

                        double montant = Double.parseDouble(message);

                        session.setMontantTemporaire(montant);
                        sessionService.sauvegarder(session);

                        sessionService.changerEtat(
                                session,
                                "ATTENTE_DESTINATAIRE");

                        yield "Montant de "
                                + montant
                                + " XOF enregistré.\n"
                                + "À quel numéro souhaitez-vous envoyer cet argent ?";

                    } else {
                        yield """
                                Montant invalide.
                                Veuillez saisir un montant supérieur à zéro.
                                Exemple : 5000
                                """;
                    }
                }

                /*
                 * TRANSFERT : SAISIE DU DESTINATAIRE
                 */
                case "ATTENTE_DESTINATAIRE" -> {

                    if (commandService.estUnNumeroValide(message)) {

                        session.setDestinataireTemporaire(message);
                        sessionService.sauvegarder(session);

                        sessionService.changerEtat(
                                session,
                                "ATTENTE_CONFIRMATION_TRANSFERT");

                        yield "Récapitulatif du transfert :\n"
                                + "Montant : "
                                + session.getMontantTemporaire()
                                + " XOF\n"
                                + "Destinataire : "
                                + session.getDestinataireTemporaire()
                                + "\n\n"
                                + "Tapez OUI pour confirmer ou NON pour annuler.";

                    } else {
                        yield """
                                Numéro invalide.
                                Veuillez saisir un numéro valide.
                                Exemple local : 0700000000
                                Exemple international : +2250700000000
                                """;
                    }
                }

                /*
                 * TRANSFERT : CONFIRMATION
                 */
                case "ATTENTE_CONFIRMATION_TRANSFERT" -> {

                    if (messageNormalise.equals("OUI")) {

                        sessionService.changerEtat(
                                session,
                                "ATTENTE_PIN_TRANSFERT");

                        yield """
                                Confirmation reçue.
                                Veuillez saisir votre code PIN pour valider l'opération :
                                """;

                    } else if (messageNormalise.equals("NON")) {

                        reinitialiserOperation(session);
                        sessionService.changerEtat(session, "ACCUEIL");

                        yield "Transfert annulé.\n\n" + afficherMenu();

                    } else {
                        yield """
                                Réponse invalide.
                                Tapez OUI pour confirmer ou NON pour annuler.
                                """;
                    }
                }

                /*
                 * TRANSFERT : VÉRIFICATION DU PIN
                 */
                case "ATTENTE_PIN_TRANSFERT" -> {

                    if (authService.verifierPin(client, message)) {

                        String codeOtp = otpService.genererOTP(client, simulation);
                        if (simulation) codeSimulation = codeOtp;

                        if (!simulation && !notificationService.envoyerCodeSecurite(telephone, codeOtp, canal, numeroTwilio)) {
                            otpService.invaliderCodes(client);
                            yield "Impossible d’envoyer le code de sécurité. Veuillez réessayer.";
                        }

                        sessionService.changerEtat(
                                session,
                                "ATTENTE_OTP_TRANSFERT");

                        yield """
                                PIN correct.
                                Un code OTP vous a été envoyé.
                                Saisissez ce code pour confirmer le transfert :
                                """;

                    } else {
                        yield """
                                PIN incorrect.
                                Veuillez réessayer ou tapez ANNULER.
                                """;
                    }
                }

                /*
                 * TRANSFERT : VALIDATION DE L'OTP
                 */
                case "ATTENTE_OTP_TRANSFERT" -> {

                    if (otpService.validerOTP(client, message, simulation)) {

                        Double montant = session.getMontantTemporaire();
                        String destinataire = session.getDestinataireTemporaire();

                        if (!simulation) coreBankingService.effectuerTransfert(client, destinataire, montant);

                        reinitialiserOperation(session);
                        sessionService.changerEtat(session, "ACCUEIL");

                        yield "Transfert effectué avec succès.\n"
                                + "Montant : "
                                + montant
                                + " XOF\n"
                                + "Destinataire : "
                                + destinataire
                                + "\n\n"
                                + "Tapez MENU pour afficher les services.";

                    } else {
                        yield """
                                Code OTP incorrect ou expiré.
                                Veuillez réessayer ou tapez ANNULER.
                                """;
                    }
                }

                /*
                 * ÉTAT INCONNU
                 */
                default -> {

                    reinitialiserOperation(session);
                    sessionService.changerEtat(session, "ACCUEIL");

                    yield "La session était dans un état inconnu.\n"
                            + "Retour au menu principal.\n\n"
                            + afficherMenu();
                }
            };
        }

        notificationService.envoyerReponse(
                telephone,
                response,
                canal, numeroTwilio);
        return new Resultat(response, codeSimulation);
    }

    private String traiterMenuAccueil(
            Session session,
            String choix) {

        return switch (choix) {

            case "1", "SOLDE", "MON SOLDE" -> {

                sessionService.changerEtat(
                        session,
                        "ATTENTE_PIN_SOLDE");

                yield """
                        Consultation de solde.
                        Veuillez saisir votre code PIN :
                        """;
            }

            case "2", "TRANSFERT", "VIREMENT" -> {

                sessionService.changerEtat(
                        session,
                        "ATTENTE_MONTANT");

                yield """
                        Transfert d'argent.
                        Quel montant souhaitez-vous envoyer ?
                        """;
            }

            case "3", "MINI-RELEVE", "MINI RELEVE", "RELEVE" -> {

                sessionService.changerEtat(
                        session,
                        "ATTENTE_PIN_RELEVE");

                yield """
                        Consultation du mini-relevé.
                        Veuillez saisir votre code PIN :
                        """;
            }

            default -> afficherMenu();
        };
    }

    private String afficherMenu() {
        return """
                Bienvenue chez SmartChat Bank.

                Choisissez une option :

                1. Consulter le solde
                   Tapez 1 ou SOLDE

                2. Effectuer un transfert
                   Tapez 2 ou TRANSFERT

                3. Consulter le mini-relevé
                   Tapez 3 ou MINI-RELEVE

                Tapez MENU à tout moment pour revenir à l'accueil.
                Tapez ANNULER pour abandonner une opération.
                """;
    }

    private void reinitialiserOperation(Session session) {

        session.setMontantTemporaire(null);
        session.setDestinataireTemporaire(null);

        sessionService.sauvegarder(session);
    }
}
