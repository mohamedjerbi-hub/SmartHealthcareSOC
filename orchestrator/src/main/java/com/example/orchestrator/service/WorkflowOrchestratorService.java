package com.example.orchestrator.service;

import com.example.orchestrator.model.Intervention;
import com.example.orchestrator.model.WorkflowLogEntry;
import com.example.telemetrie.grpc.Alerte;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
public class WorkflowOrchestratorService {

    private static final String SOAP_NS = "http://smarthealthcare.tn/dossier";

    private final RestClient restClient = RestClient.create();
    private final ObjectMapper objectMapper;

    private final List<Intervention> interventions = new CopyOnWriteArrayList<>();
    private final List<WorkflowLogEntry> workflowLogs = new CopyOnWriteArrayList<>();
    private final AtomicLong interventionSeq = new AtomicLong(1);
    private final AtomicLong logSeq = new AtomicLong(1);

    @Value("${soap.url:http://localhost:8081/ws}")
    private String soapUrl;

    @Value("${rest.url:http://localhost:8082/api}")
    private String restUrl;

    @Value("${graphql.url:http://localhost:8083/graphql}")
    private String graphqlUrl;

    public WorkflowOrchestratorService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<Intervention> getInterventions() {
        return interventions;
    }

    public Optional<Intervention> getInterventionById(Long id) {
        return interventions.stream().filter(i -> Objects.equals(i.getId(), id)).findFirst();
    }

    public List<WorkflowLogEntry> getWorkflowLogs() {
        return workflowLogs;
    }

    // Exécute le workflow complet à réception d'une alerte gRPC
    public Intervention traiterAlerte(Alerte alerte) {
        long interventionId = interventionSeq.getAndIncrement();
        long patientId = alerte.getPatientId();

        Intervention intervention = Intervention.builder()
                .id(interventionId)
                .patientId(patientId)
                .typeAlerte(alerte.getType())
                .messageAlerte(alerte.getMessage())
                .statut("EN_COURS")
                .horodatage(LocalDateTime.now())
                .build();
        interventions.add(0, intervention);

        boolean sansErreur = true;

        // 1a. SOAP getDossierPatient
        if (!executerSoapGetDossier(intervention)) {
            sansErreur = false;
        }

        // 1b. SOAP verifierDroitsCNAM (code U = urgence)
        if (!executerSoapVerifierDroits(intervention)) {
            sansErreur = false;
        }

        // 2. REST POST /rendezvous/urgence
        if (!executerRestRdvUrgence(intervention)) {
            sansErreur = false;
        }

        // 3. GraphQL mutation enregistrerIntervention
        if (!executerGraphqlEnregistrerIntervention(intervention)) {
            sansErreur = false;
        }

        intervention.setStatut(sansErreur ? "COMPLETE" : "PARTIELLE");
        log.info("Intervention #{} terminée pour patient={} (statut={})",
                interventionId, patientId, intervention.getStatut());
        return intervention;
    }

    private boolean executerSoapGetDossier(Intervention intervention) {
        long start = System.currentTimeMillis();
        try {
            String envelope = """
                    <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/"
                                      xmlns:tns="%s">
                       <soapenv:Header/>
                       <soapenv:Body>
                          <tns:getDossierPatientRequest>
                             <tns:patientId>%d</tns:patientId>
                          </tns:getDossierPatientRequest>
                       </soapenv:Body>
                    </soapenv:Envelope>
                    """.formatted(SOAP_NS, intervention.getPatientId());

            String xmlResp = restClient.post()
                    .uri(soapUrl)
                    .contentType(MediaType.TEXT_XML)
                    .body(envelope)
                    .retrieve()
                    .body(String.class);

            Document doc = parseXml(xmlResp);
            String cnam = getTagText(doc, "identifiantCnam");
            String nom = getTagText(doc, "nom");
            String prenom = getTagText(doc, "prenom");
            String service = getTagText(doc, "serviceHospitalier");
            String couverture = getTagText(doc, "couverture");

            intervention.setIdentifiantCnam(cnam);
            intervention.setNomPatient(((prenom != null ? prenom : "") + " " + (nom != null ? nom : "")).trim());
            intervention.setServiceHospitalier(service);
            intervention.setCouvertureCnam(couverture);

            ajouterLog(intervention.getId(), intervention.getPatientId(),
                    "1a. SOAP getDossierPatient", "OK", System.currentTimeMillis() - start,
                    "CNAM=" + cnam + ", couverture=" + couverture);
            return true;
        } catch (Exception e) {
            ajouterLog(intervention.getId(), intervention.getPatientId(),
                    "1a. SOAP getDossierPatient", "ERREUR", System.currentTimeMillis() - start,
                    e.getMessage());
            return false;
        }
    }

    private boolean executerSoapVerifierDroits(Intervention intervention) {
        long start = System.currentTimeMillis();
        try {
            String cnam = intervention.getIdentifiantCnam() != null ? intervention.getIdentifiantCnam() : "";
            String envelope = """
                    <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/"
                                      xmlns:tns="%s">
                       <soapenv:Header/>
                       <soapenv:Body>
                          <tns:verifierDroitsCNAMRequest>
                             <tns:identifiantCnam>%s</tns:identifiantCnam>
                             <tns:codeActe>U</tns:codeActe>
                          </tns:verifierDroitsCNAMRequest>
                       </soapenv:Body>
                    </soapenv:Envelope>
                    """.formatted(SOAP_NS, cnam);

            String xmlResp = restClient.post()
                    .uri(soapUrl)
                    .contentType(MediaType.TEXT_XML)
                    .body(envelope)
                    .retrieve()
                    .body(String.class);

            Document doc = parseXml(xmlResp);
            boolean droitsOuverts = Boolean.parseBoolean(getTagText(doc, "droitsOuverts"));
            String tauxStr = getTagText(doc, "tauxRemboursement");
            int taux = (tauxStr != null && !tauxStr.isBlank()) ? Integer.parseInt(tauxStr) : 0;
            String msg = getTagText(doc, "message");

            intervention.setDroitsOuverts(droitsOuverts);
            intervention.setTauxRemboursement(taux);

            ajouterLog(intervention.getId(), intervention.getPatientId(),
                    "1b. SOAP verifierDroitsCNAM (U)", "OK", System.currentTimeMillis() - start,
                    "droitsOuverts=" + droitsOuverts + ", taux=" + taux + "%, msg=" + msg);
            return true;
        } catch (Exception e) {
            ajouterLog(intervention.getId(), intervention.getPatientId(),
                    "1b. SOAP verifierDroitsCNAM (U)", "ERREUR", System.currentTimeMillis() - start,
                    e.getMessage());
            return false;
        }
    }

    private boolean executerRestRdvUrgence(Intervention intervention) {
        long start = System.currentTimeMillis();
        try {
            String cleanBase = restUrl.endsWith("/") ? restUrl.substring(0, restUrl.length() - 1) : restUrl;
            String targetUrl = cleanBase.endsWith("/api")
                    ? cleanBase + "/rendezvous/urgence"
                    : cleanBase + "/api/rendezvous/urgence";

            Map<String, String> payload = Map.of(
                    "patientId", String.valueOf(intervention.getPatientId()),
                    "motif", "Urgence " + intervention.getTypeAlerte() + " : " + intervention.getMessageAlerte()
            );

            String jsonResp = restClient.post()
                    .uri(targetUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(jsonResp);
            if (root.hasNonNull("id")) {
                intervention.setRdvUrgenceId(root.get("id").asLong());
            }
            if (root.hasNonNull("dateHeure")) {
                intervention.setDateRdv(root.get("dateHeure").asText());
            }

            ajouterLog(intervention.getId(), intervention.getPatientId(),
                    "2. REST POST /rendezvous/urgence", "OK", System.currentTimeMillis() - start,
                    "rdvId=" + intervention.getRdvUrgenceId() + ", date=" + intervention.getDateRdv());
            return true;
        } catch (Exception e) {
            ajouterLog(intervention.getId(), intervention.getPatientId(),
                    "2. REST POST /rendezvous/urgence", "ERREUR", System.currentTimeMillis() - start,
                    e.getMessage());
            return false;
        }
    }

    private boolean executerGraphqlEnregistrerIntervention(Intervention intervention) {
        long start = System.currentTimeMillis();
        try {
            String mutation = """
                    mutation($input: FicheInterventionInput!) {
                      enregistrerIntervention(input: $input) {
                        id
                        statut
                        horodatage
                      }
                    }
                    """;

            Map<String, Object> input = new LinkedHashMap<>();
            input.put("patientId", String.valueOf(intervention.getPatientId()));
            if (intervention.getTypeAlerte() != null && !intervention.getTypeAlerte().isBlank()) {
                input.put("typeAlerte", intervention.getTypeAlerte());
            }
            input.put("messageAlerte", intervention.getMessageAlerte());
            input.put("couvertureCnam", intervention.getCouvertureCnam());
            input.put("droitsOuverts", intervention.getDroitsOuverts());
            input.put("tauxRemboursement", intervention.getTauxRemboursement());
            if (intervention.getRdvUrgenceId() != null) {
                input.put("rdvUrgenceId", String.valueOf(intervention.getRdvUrgenceId()));
            }
            input.put("dateRdv", intervention.getDateRdv());
            input.put("statut", "URGENCE_ORCHESTREE");
            input.put("resume", "Alerte " + intervention.getTypeAlerte()
                    + " | CNAM=" + intervention.getIdentifiantCnam()
                    + " (" + intervention.getTauxRemboursement() + "%)"
                    + " | RDV=" + intervention.getDateRdv());

            Map<String, Object> body = Map.of(
                    "query", mutation,
                    "variables", Map.of("input", input)
            );

            String jsonResp = restClient.post()
                    .uri(graphqlUrl)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(jsonResp);
            if (root.has("errors") && root.get("errors").isArray() && !root.get("errors").isEmpty()) {
                throw new IllegalStateException("Erreur GraphQL : " + root.get("errors").toString());
            }
            JsonNode dataNode = root.path("data").path("enregistrerIntervention");
            if (dataNode.hasNonNull("id")) {
                intervention.setGraphqlInterventionId(dataNode.get("id").asText());
            }

            ajouterLog(intervention.getId(), intervention.getPatientId(),
                    "3. GraphQL enregistrerIntervention", "OK", System.currentTimeMillis() - start,
                    "ficheGraphqlId=" + intervention.getGraphqlInterventionId());
            return true;
        } catch (Exception e) {
            ajouterLog(intervention.getId(), intervention.getPatientId(),
                    "3. GraphQL enregistrerIntervention", "ERREUR", System.currentTimeMillis() - start,
                    e.getMessage());
            return false;
        }
    }

    private void ajouterLog(Long interventionId, Long patientId, String etape, String statut, long dureeMs, String details) {
        WorkflowLogEntry entry = WorkflowLogEntry.builder()
                .id(logSeq.getAndIncrement())
                .interventionId(interventionId)
                .patientId(patientId)
                .etape(etape)
                .statut(statut)
                .dureeMs(dureeMs)
                .details(details)
                .horodatage(LocalDateTime.now())
                .build();
        workflowLogs.add(0, entry);
        if ("OK".equals(statut)) {
            log.info("[Intervention #{}] {} -> OK ({} ms) : {}", interventionId, etape, dureeMs, details);
        } else {
            log.warn("[Intervention #{}] {} -> ERREUR ({} ms) : {}", interventionId, etape, dureeMs, details);
        }
    }

    private Document parseXml(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        return factory.newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }

    private String getTagText(Document doc, String localName) {
        NodeList nodes = doc.getElementsByTagNameNS("*", localName);
        if (nodes.getLength() > 0) {
            return nodes.item(0).getTextContent();
        }
        NodeList fallback = doc.getElementsByTagName(localName);
        return fallback.getLength() > 0 ? fallback.item(0).getTextContent() : null;
    }
}
