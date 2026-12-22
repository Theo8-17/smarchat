# Rapport d'analyse et d'avancement - SmartChat

Date d'analyse : 21 septembre 2026

## 1. Synthese generale

SmartChat est actuellement un projet backend Spring Boot pour un service de SMS/WhatsApp Banking. Le projet couvre deja les bases importantes : gestion des clients, comptes, sessions conversationnelles, OTP, transactions, administration, securite JWT et integration Twilio.

L'etat actuel correspond a un prototype backend avance. La logique metier principale est bien amorcee, surtout le parcours conversationnel permettant de consulter le solde, consulter un mini-releve et effectuer un transfert avec verification PIN + OTP. En revanche, le projet n'est pas encore pret pour une livraison finale ou une mise en production, car plusieurs parties restent simulees, certaines protections de securite sont incompletes, les tests ne passent pas dans l'environnement actuel, et le frontend Vue annonce dans le README n'est pas present dans le depot.

Estimation d'avancement globale : 60 a 65 % pour un prototype backend demonstrable, 35 a 45 % pour une application complete prete a livrer avec frontend, tests, documentation, base de donnees stable et integration bancaire reelle.

## 2. Ce qui a ete fait

### Architecture technique

Le projet est organise comme une application Spring Boot classique :

- `config` : configuration de securite, filtre JWT, point d'entree d'erreur et configuration Twilio.
- `domain` : entites JPA du domaine bancaire et conversationnel.
- `dto` : objets de transfert pour les requetes API.
- `repository` : repositories Spring Data pour l'acces aux donnees.
- `service` : logique metier, OTP, sessions, notifications, Twilio, banking et authentification.
- `web` : controleurs REST et webhook Twilio.

La configuration Gradle utilise Java 17, Spring Boot, Spring Data JPA, Spring Security, Spring Web, MariaDB, Lombok, JWT et Twilio.

### Modele de donnees

Les principales entites du projet sont deja presentes :

- `Client` : informations client, telephone, PIN, statut, comptes, sessions, messages, campagnes.
- `Compte` : compte bancaire, numero, devise, statut et relation client.
- `Transaction` : reference, type, montant, date, statut, compte source, compte destination.
- `Session` : etat courant de la conversation, expiration, montant temporaire, destinataire temporaire.
- `Otp` : code, expiration, statut d'utilisation et client associe.
- `Message` : contenu, canal, statut, client, admin et session.
- `Admin` : login, mot de passe, role et statut.
- `Campagne` : titre, contenu, type, statut et admin.
- `Canal` : enumeration pour `SMS`, `WHATSAPP` et `SIMULATION`.

Ce modele est coherent avec une application de SMS Banking : il separe les clients, comptes, operations, messages, sessions et administration.

### Parcours conversationnel

Le service `MessageProcessingService` contient deja un automate conversationnel fonctionnel :

- reconnaissance du client par numero de telephone ;
- creation ou recuperation d'une session active ;
- commande globale `MENU`, `ACCUEIL`, `0` ;
- commande globale `ANNULER` ;
- consultation de solde avec verification PIN puis OTP ;
- consultation de mini-releve avec verification PIN puis OTP ;
- transfert avec saisie du montant, saisie du destinataire, confirmation, PIN puis OTP ;
- retour au menu principal apres une operation.

Cette partie est l'un des meilleurs elements du projet, car elle donne deja une experience utilisateur claire et progressive.

### Gestion des sessions

Le projet gere des sessions conversationnelles avec :

- creation automatique d'une session si aucune session active n'existe ;
- expiration apres 15 minutes ;
- renouvellement de l'expiration a chaque changement d'etat ;
- stockage temporaire du montant et du destinataire pendant un transfert.

C'est une bonne approche pour un service SMS/WhatsApp, car l'utilisateur peut interagir et reprendre un parcours pendant une courte periode.

### Gestion des OTP

Le projet genere des OTP de 4 chiffres, les stocke en base, leur donne une duree de validite de 5 minutes et les marque comme utilises apres validation.

La logique existe et elle est suffisante pour un prototype. Elle devra cependant etre durcie pour une version finale.

### Securite administrateur

Le projet contient :

- authentification admin via `/login` ;
- chargement des admins depuis la base ;
- encodage BCrypt prevu pour les mots de passe ;
- generation de token JWT ;
- filtre JWT pour proteger les routes non publiques ;
- routes publiques pour login, simulation message et webhook Twilio.

La base de securite est donc posee.

### Integration Twilio

Une integration Twilio est en cours :

- dependance Twilio ajoutee ;
- configuration via variables d'environnement ;
- service d'envoi SMS ;
- service d'envoi WhatsApp ;
- webhook Twilio `/api/twilio/webhook` ;
- detection du canal SMS ou WhatsApp ;
- normalisation basique des numeros.

Cette partie semble etre le travail le plus recent. Elle est bien orientee, mais pas encore completement finalisee.

### API de simulation

Le controleur `/api/messages/receive` permet de tester le comportement sans Twilio, avec un corps JSON contenant le telephone, le contenu et le canal. C'est utile pour les tests Postman et les demonstrations.

## 3. Ce qui est bien fait

### Separation des couches

Le projet respecte une organisation claire : controleurs, services, repositories, entites et configuration. Cela facilite la lecture, la maintenance et l'evolution.

### Bonne logique de conversation

Le parcours utilisateur est simple et comprehensible. L'utilisateur peut taper `MENU`, choisir une action, saisir son PIN, recevoir un OTP, puis obtenir le resultat.

### Gestion des etats

L'utilisation d'un champ `etatCourant` dans `Session` est adaptee a un chatbot transactionnel. Cela permet de savoir ou l'utilisateur se trouve dans le parcours.

### Securisation progressive des operations

Les operations sensibles demandent un PIN puis un OTP. C'est une bonne logique fonctionnelle pour un service bancaire.

### Support multicanal

Le projet commence a supporter trois modes : simulation locale, SMS et WhatsApp. C'est un bon choix pour developper, tester et ensuite connecter Twilio.

### Configuration par variables d'environnement

Les identifiants Twilio sont lus depuis des variables d'environnement, ce qui evite de mettre les secrets directement dans le code.

## 4. Ce qui est mal fait ou incomplet

### Le projet ne passe pas les tests actuellement

La commande `gradlew.bat test` compile le code, mais le test Spring Boot echoue au chargement du contexte. La cause observee est la connexion MariaDB refusee sur `localhost:3306`. Hibernate ne peut donc pas determiner le dialecte SQL.

Conclusion : le code compile, mais l'application ne peut pas demarrer correctement en test sans base MariaDB active ou configuration de test separee.

### Le frontend Vue annonce n'existe pas dans le depot

Le README indique une application Spring Boot et Vue JS SMS Banking, mais aucun dossier frontend Vue n'est present dans le depot analyse. Si le projet doit etre complet, l'interface admin ou dashboard reste donc a creer ou a reintegrer.

### Le service Core Banking est simule

`CoreBankingService` retourne un solde fixe, un mini-releve fixe et simule le transfert avec un affichage console. Cela suffit pour une demonstration, mais pas pour une vraie application bancaire.

### La securite du PIN est insuffisante

Le PIN client est compare directement avec `equals`. Cela signifie que le PIN semble stocke en clair ou du moins traite comme une valeur brute. Pour une application bancaire, le PIN doit etre hashe et verifie avec un algorithme adapte.

### Le JWT n'est pas stable entre les redemarrages

La cle JWT est generee automatiquement au demarrage. Apres un redemarrage serveur, tous les tokens emis auparavant deviennent invalides. Pour une livraison, la cle doit venir d'une variable d'environnement ou d'un coffre de secrets.

### Les OTP sont affiches en console

Le code affiche les OTP avec `System.out.println` en mode debug. C'est acceptable pendant le developpement, mais dangereux en production. Les OTP ne doivent pas apparaitre dans les logs.

### Twilio n'est pas encore suffisamment protege

Le webhook Twilio accepte les requetes sans verifier la signature Twilio. Une personne externe pourrait appeler l'endpoint si elle connait l'URL. Il faut ajouter la verification de signature Twilio.

### La gestion des erreurs est trop simple

Plusieurs erreurs sont seulement affichees en console. Il manque une strategie propre de logs, d'erreurs API, de codes HTTP et de reponses metier.

### Le modele `Compte` contient une methode non implementee

La methode `getSolde()` lance une `UnsupportedOperationException`. Si elle est appelee, elle fera planter le parcours concerne.

### Les messages ne semblent pas historises

Il existe une entite `Message`, mais le flux conversationnel ne sauvegarde pas clairement les messages entrants et sortants. Pour un service bancaire, l'historique est important pour audit, support et suivi.

### Les tests sont presque absents

Il n'existe qu'un test `contextLoads`. Il n'y a pas de tests unitaires pour :

- validation du PIN ;
- generation et validation OTP ;
- expiration de session ;
- parcours solde ;
- parcours transfert ;
- normalisation telephone ;
- webhook Twilio ;
- securite JWT.

## 5. Ce qu'il faut ajouter

### Priorite haute

1. Ajouter un profil de test avec base H2 ou MariaDB de test.
2. Corriger le test de demarrage Spring Boot.
3. Ajouter une vraie configuration JWT via variable d'environnement.
4. Hasher les PIN clients et ne jamais les stocker en clair.
5. Supprimer les logs d'OTP.
6. Verifier la signature des webhooks Twilio.
7. Sauvegarder tous les messages entrants et sortants.
8. Remplacer le Core Banking simule par une interface claire ou un connecteur mock/prod.

### Priorite moyenne

1. Ajouter des tests unitaires sur les services principaux.
2. Ajouter des tests d'integration pour `/api/messages/receive` et `/api/twilio/webhook`.
3. Ajouter un jeu de donnees de demonstration : admin, client, compte.
4. Ameliorer la validation des DTO avec `jakarta.validation`.
5. Ajouter une documentation API avec exemples Postman ou Swagger/OpenAPI.
6. Ajouter une vraie gestion des erreurs avec reponses JSON standardisees.
7. Ajouter des logs propres avec SLF4J au lieu de `System.out.println`.

### Priorite basse

1. Nettoyer les commentaires temporaires ou trop informels.
2. Corriger le nom `smarchat` dans le README.
3. Harmoniser le formatage Gradle.
4. Ajouter une documentation d'installation locale.
5. Ajouter Docker Compose pour MariaDB.

## 6. Ce qu'il faut retirer ou eviter

- Retirer les affichages `DEBUG OTP`.
- Retirer les logs console contenant des donnees sensibles.
- Eviter `ddl-auto=update` pour un environnement de production.
- Eviter les valeurs metier hardcodees comme le solde fixe.
- Eviter les `RuntimeException` generiques pour les erreurs bancaires.
- Eviter d'exposer des entites JPA directement dans les reponses API admin.
- Eviter de garder un endpoint de simulation public en production.

## 7. Ce qui reste a faire pour terminer le projet

### Backend

- Finaliser la configuration base de donnees.
- Ajouter un profil `dev`, `test` et `prod`.
- Ajouter une configuration de test qui ne depend pas de MariaDB locale.
- Finaliser la securite JWT.
- Finaliser la securite PIN et OTP.
- Implementer l'historisation des messages.
- Implementer la vraie logique transactionnelle ou une interface propre vers le core banking.
- Ajouter la verification Twilio.
- Ajouter les tests.

### Frontend / Dashboard admin

Le frontend n'est pas present dans le depot. S'il fait partie du cahier des charges, il reste a faire :

- page de connexion admin ;
- dashboard des clients ;
- consultation des messages ;
- consultation des transactions ;
- gestion des campagnes ;
- visualisation des sessions ou conversations ;
- interface de test d'envoi SMS/WhatsApp.

### Base de donnees

- Fournir un script SQL ou une migration Flyway/Liquibase.
- Ajouter des donnees de test.
- Definir les contraintes importantes.
- Eviter de dependre uniquement de `hibernate.ddl-auto=update`.

### Documentation

- Corriger et completer le README.
- Documenter les variables d'environnement.
- Documenter les endpoints API.
- Documenter le scenario utilisateur.
- Documenter comment lancer MariaDB, l'application et les tests.

### Deploiement

- Ajouter un fichier `.env.example`.
- Ajouter Docker Compose pour MariaDB.
- Ajouter un profil production.
- Ajouter des logs applicatifs propres.
- Ajouter une procedure de deploiement.

## 8. Etat d'avancement par module

| Module | Etat | Avancement estime |
| --- | --- | --- |
| Structure Spring Boot | Fonctionnelle | 80 % |
| Modele JPA | Bien avance | 70 % |
| Repositories | En place | 75 % |
| Conversation SMS/WhatsApp | Bien avance | 75 % |
| Sessions | Bien avance | 70 % |
| OTP | Fonctionnel mais a securiser | 60 % |
| Auth admin JWT | Present mais a durcir | 55 % |
| Integration Twilio | En cours | 55 % |
| Core banking | Simule | 25 % |
| Transactions reelles | Partiel | 35 % |
| Historique messages | Modele present, flux incomplet | 35 % |
| Frontend Vue | Non trouve dans le depot | 0 % |
| Tests | Tres faible | 10 % |
| Documentation | Tres faible | 15 % |
| Deploiement | Non finalise | 15 % |

## 9. Priorites recommandees pour terminer

1. Faire passer les tests avec une base de test independante.
2. Ajouter un vrai README avec installation, variables et endpoints.
3. Remplacer les simulations critiques par des interfaces propres.
4. Securiser PIN, OTP, JWT et webhook Twilio.
5. Ajouter l'historique complet des messages.
6. Ajouter les tests du parcours complet : solde, releve, transfert.
7. Creer ou reintegrer le frontend Vue.
8. Preparer un jeu de donnees de demonstration.
9. Ajouter Docker Compose pour faciliter le lancement.
10. Nettoyer les logs et commentaires temporaires.

## 10. Conclusion

SmartChat est une bonne base de projet de stage : l'idee est claire, le domaine bancaire est bien represente, le parcours conversationnel est deja utilisable en simulation, et l'integration Twilio est en cours. Le projet montre une vraie logique applicative et pas seulement des CRUD.

Le principal travail restant concerne la finition : tests, securite, documentation, frontend, base de donnees, integration bancaire et fiabilisation Twilio. Pour une soutenance ou demonstration, le projet peut etre presente comme un prototype fonctionnel de SMS/WhatsApp Banking. Pour une livraison professionnelle, il faut encore stabiliser les aspects securite, audit, tests et deploiement.
