package com.example.soapservice.endpoint;

import com.example.soapservice.gen.Acte;
import com.example.soapservice.gen.CodeActe;
import com.example.soapservice.gen.ComparerGarantiesRequest;
import com.example.soapservice.gen.ComparerGarantiesResponse;
import com.example.soapservice.gen.ConsulterHistoriqueRequest;
import com.example.soapservice.gen.ConsulterHistoriqueResponse;
import com.example.soapservice.gen.EmettreFeuilleDeSoinsRequest;
import com.example.soapservice.gen.EmettreFeuilleDeSoinsResponse;
import com.example.soapservice.gen.GetDossierPatientRequest;
import com.example.soapservice.gen.GetDossierPatientResponse;
import com.example.soapservice.gen.PatientInfo;
import com.example.soapservice.gen.VerifierDroitsCNAMRequest;
import com.example.soapservice.gen.VerifierDroitsCNAMResponse;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;

import javax.xml.datatype.DatatypeConfigurationException;
import javax.xml.datatype.DatatypeFactory;
import javax.xml.datatype.XMLGregorianCalendar;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Endpoint
public class DossierPatientEndpoint {

    private static final String NAMESPACE_URI = "http://smarthealthcare.tn/dossier";

    // Données en mémoire (5 patients de départ + historiques d'actes)
    private static final Map<Long, PatientInfo> patients = new HashMap<>();
    private static final Map<Long, List<Acte>> historiques = new HashMap<>();

    // Taux de remboursement CNAM (%) par code acte
    private static final Map<String, Integer> TAUX_ACTE = Map.of(
            "C", 80,
            "CS", 80,
            "K", 80,
            "B", 50,
            "U", 80
    );

    // Tarif unitaire de référence par code acte
    private static final Map<String, Double> TARIFS_ACTE = Map.of(
            "C", 40.0,
            "CS", 60.0,
            "K", 150.0,
            "B", 50.0,
            "U", 80.0
    );

    static {
        patients.put(1L, creerPatient(1L, "CNAM-0001", "Ben Salah", "Ahmed", "Cardiologie"));
        patients.put(2L, creerPatient(2L, "CNAM-0002", "Trabelsi", "Meriem", "Endocrinologie"));
        patients.put(3L, creerPatient(3L, "CNAM-0003", "Gharbi", "Karim", "Pneumologie"));
        patients.put(4L, creerPatient(4L, "CNAM-0004", "Jlassi", "Sana", "Cardiologie"));
        patients.put(5L, creerPatient(5L, "CNAM-0005", "Mansour", "Youssef", "Chirurgie"));

        // Listes mutables pour permettre l'ajout via emettreFeuilleDeSoins
        historiques.put(1L, new ArrayList<>(List.of(creerActe(CodeActe.C, LocalDate.now().minusDays(10)))));
        historiques.put(2L, new ArrayList<>(List.of(creerActe(CodeActe.CS, LocalDate.now().minusDays(5)))));
        historiques.put(3L, new ArrayList<>(List.of(creerActe(CodeActe.K, LocalDate.now().minusDays(2)))));
    }

    // ---------- 1. verifierDroitsCNAM ----------
    @PayloadRoot(namespace = NAMESPACE_URI, localPart = "verifierDroitsCNAMRequest")
    @ResponsePayload
    public VerifierDroitsCNAMResponse verifierDroitsCNAM(@RequestPayload VerifierDroitsCNAMRequest request) {
        VerifierDroitsCNAMResponse response = new VerifierDroitsCNAMResponse();

        String identifiantCnam = request.getIdentifiantCnam();
        Optional<PatientInfo> patient = (identifiantCnam == null || identifiantCnam.isBlank())
                ? Optional.empty()
                : patients.values().stream()
                    .filter(p -> identifiantCnam.equals(p.getIdentifiantCnam()))
                    .findFirst();

        if (patient.isEmpty()) {
            response.setDroitsOuverts(false);
            response.setTauxRemboursement(0);
            response.setMessage("Patient inconnu ou identifiant CNAM invalide");
            return response;
        }

        String code = request.getCodeActe() != null ? request.getCodeActe().value() : "";
        int taux = TAUX_ACTE.getOrDefault(code, 0);

        response.setDroitsOuverts(true);
        response.setTauxRemboursement(taux);
        response.setMessage("Droits vérifiés pour l'acte " + code + " (" + taux + "%)");
        return response;
    }

    // ---------- 2. emettreFeuilleDeSoins ----------
    @PayloadRoot(namespace = NAMESPACE_URI, localPart = "emettreFeuilleDeSoinsRequest")
    @ResponsePayload
    public EmettreFeuilleDeSoinsResponse emettreFeuilleDeSoins(@RequestPayload EmettreFeuilleDeSoinsRequest req) {
        EmettreFeuilleDeSoinsResponse resp = new EmettreFeuilleDeSoinsResponse();

        if (!patients.containsKey(req.getPatientId()) || req.getCodeActe() == null) {
            resp.setNumeroFeuille("N/A");
            resp.setMontantTotal(0.0);
            resp.setPartAssurance(0.0);
            return resp;
        }

        String code = req.getCodeActe().value();
        double montantTotal = TARIFS_ACTE.getOrDefault(code, 0.0);
        int taux = TAUX_ACTE.getOrDefault(code, 0);
        double partAssurance = montantTotal * taux / 100.0;

        resp.setNumeroFeuille("FEU-" + System.currentTimeMillis());
        resp.setMontantTotal(montantTotal);
        resp.setPartAssurance(partAssurance);

        // Ajoute l'acte certifié à l'historique du patient
        historiques.computeIfAbsent(req.getPatientId(), k -> new ArrayList<>())
                .add(creerActe(req.getCodeActe(), LocalDate.now()));
        return resp;
    }

    // ---------- 3. consulterHistorique ----------
    @PayloadRoot(namespace = NAMESPACE_URI, localPart = "consulterHistoriqueRequest")
    @ResponsePayload
    public ConsulterHistoriqueResponse consulterHistorique(@RequestPayload ConsulterHistoriqueRequest req) {
        ConsulterHistoriqueResponse resp = new ConsulterHistoriqueResponse();
        List<Acte> hist = historiques.getOrDefault(req.getPatientId(), Collections.emptyList());
        resp.getActes().addAll(hist);
        return resp;
    }

    // ---------- 4. comparerGaranties ----------
    @PayloadRoot(namespace = NAMESPACE_URI, localPart = "comparerGarantiesRequest")
    @ResponsePayload
    public ComparerGarantiesResponse comparerGaranties(@RequestPayload ComparerGarantiesRequest req) {
        ComparerGarantiesResponse resp = new ComparerGarantiesResponse();
        String code1 = req.getCodeActe1() != null ? req.getCodeActe1().value() : "";
        String code2 = req.getCodeActe2() != null ? req.getCodeActe2().value() : "";
        int t1 = TAUX_ACTE.getOrDefault(code1, 0);
        int t2 = TAUX_ACTE.getOrDefault(code2, 0);
        resp.setTaux1(t1);
        resp.setTaux2(t2);
        resp.setDifference(Math.abs(t1 - t2));
        return resp;
    }

    // ---------- 5. getDossierPatient ----------
    @PayloadRoot(namespace = NAMESPACE_URI, localPart = "getDossierPatientRequest")
    @ResponsePayload
    public GetDossierPatientResponse getDossierPatient(@RequestPayload GetDossierPatientRequest req) {
        GetDossierPatientResponse resp = new GetDossierPatientResponse();
        PatientInfo pi = patients.get(req.getPatientId());
        if (pi == null) {
            resp.setPatient(new PatientInfo());
            resp.setCouverture("inconnue");
            return resp;
        }
        resp.setPatient(pi);
        resp.setCouverture("complète");
        return resp;
    }

    // ---------- Helpers de construction des types JAXB générés ----------
    private static PatientInfo creerPatient(long id, String cnam, String nom, String prenom, String service) {
        PatientInfo p = new PatientInfo();
        p.setPatientId(id);
        p.setIdentifiantCnam(cnam);
        p.setNom(nom);
        p.setPrenom(prenom);
        p.setServiceHospitalier(service);
        return p;
    }

    private static Acte creerActe(CodeActe codeActe, LocalDate date) {
        Acte acte = new Acte();
        acte.setCodeActe(codeActe);
        acte.setDate(versXmlDate(date));
        return acte;
    }

    private static XMLGregorianCalendar versXmlDate(LocalDate localDate) {
        try {
            return DatatypeFactory.newInstance().newXMLGregorianCalendar(localDate.toString());
        } catch (DatatypeConfigurationException e) {
            throw new IllegalStateException("Erreur de conversion XMLGregorianCalendar", e);
        }
    }
}
