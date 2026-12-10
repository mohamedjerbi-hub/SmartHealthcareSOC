# Plateforme Smart Healthcare (Projet SOC 2026-2027)

Plateforme distribuée de suivi médical et télémétrie temps réel combinant **REST**, **SOAP (Contract-First)**, **GraphQL**, **gRPC (streaming)**, une **API Gateway**, un **orchestrateur** et un **client web**.

## Prérequis

- **Exécution via Docker (recommandée) :** Docker Desktop / Docker Compose v2
- **Exécution locale sans Docker :** Java 17 (JDK), Maven (ou `mvnw.cmd`), Python 3 (optionnel pour servir `web-client`)

## Tableau des services et ports

| Service | Technologie | Port | Rôle |
| --- | --- | --- | --- |
| `web-client` | HTML / CSS / JS + Nginx | `3000` | Portail unifié (Accueil, Médecin + Explorateur GraphQL, Patient, Assurance, Workflow, Contrats) et alertes en direct |
| `api-gateway` | Spring Cloud Gateway `2025.0.1` | `8888` (interne `8080`) | Point d'entrée unique HTTP + CORS global |
| `soap-service` | Spring-WS (XSD / WSDL) | `8081` | Dossier patient & droits CNAM (`/ws/dossierPatient.wsdl`) |
| `rest-service` | Spring MVC + JPA H2 | `8082` | Portail patient : profils, créneaux, RDV, ordonnances |
| `graphql-service` | Spring GraphQL + JPA H2 | `8083` | Tableau de bord médical & fiches d'intervention |
| `orchestrator` | Spring Boot + gRPC + RestClient | `8085` | Orchestration automatique des alertes critiques |
| `grpc-service` | Spring gRPC `0.12.0` | `9090` | Télémétrie temps réel et détection des seuils critiques |
| `sensor-simulator` | Java 17 + client gRPC | — | Générateur de constantes vitales en streaming |

## Lancement avec Docker

```bash
git clone https://github.com/mohamedjerbi-hub/SmartHealthcareSOC.git
cd SmartHealthcareSOC
docker compose up --build -d
```

Pour simuler une crise via le conteneur `sensor-simulator` :

```powershell
docker compose run --rm sensor-simulator --patient=1 --critique --duree=12
```

## URLs utiles

- **Client Web :** `http://localhost:3000`
- **API Gateway :** `http://localhost:8888`
  - REST via gateway : `http://localhost:8888/api/rest/patients`
  - WSDL SOAP via gateway : `http://localhost:8888/api/soap/dossierPatient.wsdl`
  - GraphQL via gateway : `http://localhost:8888/api/graphql`
  - Orchestrateur via gateway : `http://localhost:8888/api/orchestrator/interventions`
- **Accès directs (dev) :**
  - Swagger UI (`rest-service`) : `http://localhost:8082/swagger-ui.html`
  - WSDL (`soap-service`) : `http://localhost:8081/ws/dossierPatient.wsdl`
  - GraphiQL (`graphql-service`) : `http://localhost:8083/graphiql`
  - Journal Workflow (`orchestrator`) : `http://localhost:8085/workflow/log`

## Scénario de démonstration en 6 étapes

1. **Ouvrir l'interface web :** accéder à `http://localhost:3000` et vérifier dans le bandeau que la gateway est `http://localhost:8888`.
2. **Consulter le tableau de bord Médecin (GraphQL) :** filtrer les patients par niveau de risque `ELEVE`, puis cliquer sur **Détails** sur *Ahmed Ben Salah* (`CNAM-0001`) pour inspecter ses constantes, alertes et traitement.
3. **Gérer un rendez-vous côté Patient (REST) :** basculer sur l'onglet **Patient**, choisir une date pour consulter les créneaux libres de 30 min, cliquer sur un créneau pour créer un rendez-vous et tester la modification du profil.
4. **Vérifier les droits CNAM côté Assurance (SOAP) :** ouvrir l'onglet **Assurance**, tester `CNAM-0001` avec le code acte `U` (droits ouverts à `80 %`) et observer l'enveloppe XML échangée.
5. **Déclencher une crise cardiaque (gRPC -> Orchestrator) :** cliquer sur le bouton rouge **Simuler une crise cardiaque** dans le panneau *Alertes en direct* (ou lancer `sensor-simulator --patient=1 --critique`). Sous 3 secondes, une bannière rouge s'affiche avec l'alerte critique, les droits CNAM et le rendez-vous d'urgence créé.
6. **Auditer l'orchestration complète :** ouvrir l'onglet **Workflow** pour consulter les étapes (`1a. SOAP getDossierPatient`, `1b. SOAP verifierDroitsCNAM (U)`, `2. REST POST /rendezvous/urgence`, `3. GraphQL enregistrerIntervention`), leurs statuts et durées, puis revenir dans **Médecin** pour voir la nouvelle `FicheIntervention` persistée.

## Documentation des contrats

- [Architecture & séquences](docs/architecture.md)
- [Spécification OpenAPI (REST)](docs/openapi.yaml)
- [Schéma XSD](docs/dossier.xsd) et [WSDL (SOAP)](docs/dossierPatient.wsdl)
- [Schéma GraphQL](docs/schema.graphqls)
- [Contrat Protobuf (gRPC)](docs/telemetrie.proto)
