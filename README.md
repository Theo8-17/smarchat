# SmartChat Banking

Application de messagerie bancaire composée d’un backend Spring Boot, d’une base MariaDB et d’un backoffice Vue. Le backoffice gère les clients, les offres et les souscriptions, et affiche les messages. Il ne réalise aucun encaissement.

## Prérequis

- Java 17 et le wrapper Gradle fourni dans `smartchat/`
- MariaDB et une base `smartchat_db`
- Node.js et npm pour le backoffice
- Un compte Twilio uniquement pour les échanges réels SMS ou WhatsApp

## Démarrage local sous Windows

1. Démarrer MariaDB et créer la base `smartchat_db` si elle n’existe pas. Adapter les paramètres `spring.datasource.*` dans `smartchat/src/main/resources/application.properties` à votre installation. Hibernate met à jour le schéma au démarrage.
2. Depuis `smartchat/`, exécuter `.\gradlew.bat bootRun`. L’API écoute sur `http://localhost:8080`.
3. Depuis `backoffice/`, exécuter `npm.cmd install` puis `npm.cmd run dev`.
4. Ouvrir `http://localhost:5173` et utiliser un compte administrateur enregistré en base avec un mot de passe BCrypt.

Pour une autre adresse API, définir `VITE_API_URL` avant de démarrer Vite. Les origines locales autorisées par CORS sont `http://localhost:5173` et `http://127.0.0.1:5173`.

## Administration

La connexion utilise `POST /login` avec les champs JSON `username` et `password`. Le jeton retourné dans l’en-tête `Authorization` permet d’accéder aux routes `/api/admin/**`.

- **Tableau de bord** présente les compteurs et les souscriptions récentes.
- **Clients** permet de créer et modifier une fiche et d’activer ou désactiver le service.
- **Souscriptions** permet d’attribuer une offre à un client, puis de modifier le statut. La date de fin dépend de la durée de l’offre.
- **Messages** affiche l’historique.
- **Paramètres** permet de créer, modifier et activer les offres.

### Simulateur de messagerie

Depuis **Messages → Ouvrir le simulateur**, ou sur `http://localhost:5173/simulateur`, connectez-vous avec un compte administrateur et sélectionnez un client. Envoyez `MENU`, puis les commandes du parcours. Le simulateur affiche les réponses et les codes OTP de test. Les PIN et OTP sont masqués dans l’historique du backoffice.

Les échanges simulés sont enregistrés avec le canal `SIMULATION` et utilisent une session distincte des SMS réels. Aucun SMS Twilio ni transfert bancaire réel n’est déclenché par le simulateur. Les messages SMS continuent d’apparaître via la synchronisation Twilio.

### Clients et synchronisation Twilio

Le formulaire de souscription propose les clients du mock bancaire et les clients déjà présents dans SmartChat. Un client du mock encore absent de SmartChat doit renseigner son téléphone avant la souscription. Les entrées `CB-DEMO-*` sont des données fictives.

À la création d’une fiche, SmartChat tente de synchroniser le numéro avec la Contact API Twilio et envoie le SMS de bienvenue si l’accord du client est coché. Le pays est renseigné dans la fiche. Le code postal est transmis lorsqu’il est disponible et peut être exigé par Twilio. Cette API SMS est un pilote à accès limité. Un refus ou une configuration manquante apparaît dans la fiche. Après correction, l’action de synchronisation permet de réessayer. Un SMS déjà accepté par Twilio n’est pas renvoyé par cette action.

L’écran Messages importe les messages Twilio associés aux expéditeurs configurés et aux clients connus. Il actualise les statuts à l’ouverture, à la demande et toutes les 60 secondes lorsque cet écran est ouvert. La lecture est limitée aux 1 000 messages les plus récents par expéditeur et sens. Les messages des expéditeurs configurés peuvent aussi apparaître comme contacts externes. Les codes détectés sont masqués.

Une offre déjà souscrite ne peut pas être supprimée. Le PIN du client ne figure pas dans les réponses des vues d’administration.

## Messagerie et Twilio

`smartchat.canal-defaut` vaut `SMS` par défaut. Pour une simulation locale dans Postman, envoyer un POST JSON à `http://localhost:8080/api/messages/receive` avec `telephone`, `contenu` et éventuellement `canal`. Exemple

```json
{"telephone":"+2250100000001","contenu":"MENU","canal":"SIMULATION"}
```

Le numéro doit correspondre à un client enregistré. Les valeurs de `canal` sont `SIMULATION`, `SMS` et `WHATSAPP`. Les deux derniers peuvent entraîner un envoi facturé.

Pour Twilio, définir les variables d’environnement `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_SMS_NUMBER` et `TWILIO_WHATSAPP_NUMBER` selon les canaux utilisés. Ne pas enregistrer les secrets dans Git.

Configurer chez Twilio un webhook HTTP **POST** vers l’URL HTTPS publique terminant par `/api/twilio/webhook`. Derrière un proxy ou un tunnel, définir `TWILIO_WEBHOOK_URL` avec **l’URL publique exacte** configurée chez Twilio, y compris sa chaîne de requête éventuelle. Le backend utilise cette URL pour vérifier `X-Twilio-Signature`. Actualiser la variable et la configuration Twilio si le tunnel change d’adresse. Sans cette variable, la vérification utilise l’URL reçue par Spring.

## Vérifications

Dans `smartchat/`, exécuter `.\gradlew.bat test`. Les tests utilisent H2 en mémoire et ne modifient pas MariaDB. Ils couvrent la connexion, les accès protégés, le cycle de souscription et la signature du webhook avec une URL publique de test derrière un proxy simulé.

Dans `backoffice/`, exécuter `npm.cmd run build`.

Pour valider le déploiement réel, utiliser l’URL HTTPS exacte du tunnel ou du proxy et vérifier dans les journaux Twilio que le POST reçoit une réponse HTTP 200. Les tests locaux ne vérifient pas la disponibilité du domaine public ni la livraison opérateur.

Pour contrôler le proxy et la signature sans déclencher d’envoi, définir `TWILIO_WEBHOOK_URL` et `TWILIO_AUTH_TOKEN` dans l’environnement, puis lancer avec PowerShell 7 depuis la racine

```powershell
.\scripts\test-webhook-public.ps1
```

Le script attend un HTTP 403 sans signature puis un HTTP 400 avec une signature valide et un destinataire absent. Il vérifie l’accès public et la validation de signature. Un échange Twilio réel reste nécessaire pour vérifier la livraison.

### Tunnel de développement

Depuis la racine, lancer `ngrok http http://127.0.0.1:8080 --traffic-policy-file config/ngrok-webhook-policy.yml --inspect=false`. La règle limite l’accès public aux requêtes POST sur `/api/twilio/webhook`.

Définir `TWILIO_WEBHOOK_URL` dans le terminal du backend avec l’URL HTTPS affichée par ngrok suivie de `/api/twilio/webhook`, puis redémarrer Spring Boot. Dans Twilio, renseigner cette même URL comme webhook des messages entrants en POST. Si l’adresse du tunnel change, mettre les deux configurations à jour.

## Limites de développement

La route de simulation `/api/messages/receive` est publique pour les essais locaux. Restreindre son accès avant une exposition en production. Le secret JWT actuel est généré au démarrage, ce qui invalide les sessions après redémarrage. Utiliser une gestion durable des secrets et une configuration de déploiement adaptée avant mise en production.
