# Backoffice SmartChat

Interface Vue pour l’administration SmartChat Banking.

## Démarrer

1. Démarrer MariaDB/XAMPP.
2. Démarrer le backend Spring Boot dans `smartchat/` sur le port `8080`.
3. Dans ce dossier, lancer `npm install`, puis `npm run dev`.
4. Ouvrir <http://localhost:5173/> et se connecter avec le compte administrateur déjà enregistré dans la base.

Le serveur du backoffice utilise l’API `http://localhost:8080`. Une autre adresse peut être définie avec `VITE_API_URL`.

## Écrans

- **Tableau de bord** : compteurs et dernières souscriptions.
- **Clients** : recherche, création, modification, activation du service et attribution d’une offre.
- **Souscriptions** : création, dates calculées selon la durée, suspension, réactivation et clôture.
- **Messages** : consultation et recherche dans l’historique.
- **Paramètres** : création, modification et activation des offres.

La souscription enregistre l’offre et sa période. Aucun paiement n’est encaissé dans le backoffice.

Les données des clients sont renvoyées par des vues d’administration qui ne contiennent pas le PIN.
