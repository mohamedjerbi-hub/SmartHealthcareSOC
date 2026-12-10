# Architecture Smart Healthcare

## 1. Vue d'ensemble des services

```mermaid
flowchart LR
    Web["web-client (Nginx :3000)"]
    Sim["sensor-simulator (Java gRPC Client)"]
    GW["api-gateway (Spring Cloud Gateway :8888 -> :8080)"]

    REST["rest-service (Spring MVC :8082)"]
    SOAP["soap-service (Spring-WS :8081 /ws)"]
    GQL["graphql-service (Spring GraphQL :8083)"]
    GRPC["grpc-service (Spring gRPC :9090)"]
    ORCH["orchestrator (Spring Boot :8085)"]

    Web -->|"HTTP REST / GraphQL / SOAP"| GW

    GW -->|"/api/rest/** -> /api/**"| REST
    GW -->|"/api/soap/** -> /ws/**"| SOAP
    GW -->|"/api/graphql -> /graphql"| GQL
    GW -->|"/api/orchestrator/** -> /**"| ORCH

    Sim -->|"gRPC EnvoyerConstantes (stream)"| GRPC
    ORCH -->|"gRPC SuivreAlertes / EnvoyerConstantes"| GRPC
    ORCH -->|"SOAP XML (getDossierPatient, verifierDroitsCNAM)"| SOAP
    ORCH -->|"REST POST /api/rendezvous/urgence"| REST
    ORCH -->|"GraphQL mutation enregistrerIntervention"| GQL
```

## 2. Séquence du workflow d'alerte critique

```mermaid
sequenceDiagram
    autonumber
    participant Sim as sensor-simulator / web-client
    participant GW as api-gateway (:8888)
    participant GRPC as grpc-service (:9090)
    participant ORCH as orchestrator (:8085)
    participant SOAP as soap-service (:8081)
    participant REST as rest-service (:8082)
    participant GQL as graphql-service (:8083)
    participant Web as web-client (:3000)

    Note over ORCH,GRPC: Abonnement permanent au démarrage (reconnexion 5 s)
    ORCH->>GRPC: SuivreAlertes(clientId="orchestrator", patientId=0)

    alt Déclenchement depuis web-client
        Web->>GW: POST /api/orchestrator/simulate/1
        GW->>ORCH: POST /simulate/1
        ORCH->>GRPC: EnvoyerConstantes(stream 3 constantes critiques)
    else Déclenchement depuis sensor-simulator
        Sim->>GRPC: EnvoyerConstantes(stream Constante --critique)
    end

    GRPC-->>GRPC: Détecte seuil (FC > 140, SpO2 < 90, Temp > 39.5, chute)
    GRPC-->>ORCH: stream Alerte(CRITIQUE)

    ORCH->>SOAP: 1a. getDossierPatient(patientId)
    SOAP-->>ORCH: PatientInfo + couverture
    ORCH->>SOAP: 1b. verifierDroitsCNAM(identifiantCnam, codeActe="U")
    SOAP-->>ORCH: droitsOuverts + tauxRemboursement (80%)

    ORCH->>REST: 2. POST /api/rendezvous/urgence
    REST-->>ORCH: RendezVous(id, dateHeure, statut=URGENCE)

    ORCH->>GQL: 3. mutation enregistrerIntervention(input)
    GQL-->>ORCH: FicheIntervention(id, statut=URGENCE_ORCHESTREE)

    loop Polling toutes les 3 s
        Web->>GW: GET /api/orchestrator/interventions
        GW->>ORCH: GET /interventions
        ORCH-->>Web: Nouvelle intervention -> Bannière rouge affichée
    end
```

## 3. Choix techniques et résilience

- **Point d'entrée unique pour le navigateur :** `web-client` appelle uniquement `api-gateway` (`http://localhost:8888`).
- **Tolérance aux pannes dans l'orchestrateur :** chaque étape (SOAP, REST, GraphQL) est tracée dans le journal `/workflow/log` (`OK` ou `ERREUR`, durée en ms). En cas d'échec d'une étape, l'orchestrateur poursuit les étapes suivantes et marque l'intervention `PARTIELLE`.
- **Reconnexion gRPC automatique :** `orchestrator` relance l'abonnement `SuivreAlertes` toutes les 5 secondes si `grpc-service` est indisponible ou redémarre.
