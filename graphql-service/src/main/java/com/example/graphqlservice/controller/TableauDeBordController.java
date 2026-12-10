package com.example.graphqlservice.controller;

import com.example.graphqlservice.dto.FicheInterventionInput;
import com.example.graphqlservice.model.*;
import com.example.graphqlservice.repository.*;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Controller
public class TableauDeBordController {

    private final PatientRepository patientRepo;
    private final ConstanteVitaleRepository constRepo;
    private final AlerteRepository alerteRepo;
    private final TraitementRepository traitementRepo;
    private final ActeSoinRepository acteSoinRepo;
    private final FicheInterventionRepository ficheRepo;

    public TableauDeBordController(PatientRepository patientRepo,
                                   ConstanteVitaleRepository constRepo,
                                   AlerteRepository alerteRepo,
                                   TraitementRepository traitementRepo,
                                   ActeSoinRepository acteSoinRepo,
                                   FicheInterventionRepository ficheRepo) {
        this.patientRepo = patientRepo;
        this.constRepo = constRepo;
        this.alerteRepo = alerteRepo;
        this.traitementRepo = traitementRepo;
        this.acteSoinRepo = acteSoinRepo;
        this.ficheRepo = ficheRepo;
    }

    // ---------- Queries ----------

    @QueryMapping
    public Patient patient(@Argument Long id) {
        return patientRepo.findById(id).orElse(null);
    }

    @QueryMapping
    public List<Patient> patients(@Argument String serviceHospitalier,
                                  @Argument String pathologie,
                                  @Argument NiveauRisque niveauRisque) {
        return patientRepo.findAll().stream()
                .filter(p -> serviceHospitalier == null || serviceHospitalier.isBlank()
                        || p.getServiceHospitalier().equalsIgnoreCase(serviceHospitalier))
                .filter(p -> pathologie == null || pathologie.isBlank()
                        || p.getPathologie().toLowerCase().contains(pathologie.toLowerCase()))
                .filter(p -> niveauRisque == null || p.getNiveauRisque() == niveauRisque)
                .collect(Collectors.toList());
    }

    @QueryMapping
    public List<Alerte> alertesRecentes(@Argument Long patientId, @Argument Integer limit) {
        List<Alerte> list = (patientId != null)
                ? alerteRepo.findByPatientIdOrderByHorodatageDesc(patientId)
                : alerteRepo.findAllByOrderByHorodatageDesc();
        int max = (limit != null && limit > 0) ? limit : 10;
        return list.stream().limit(max).collect(Collectors.toList());
    }

    @QueryMapping
    public FicheIntervention ficheIntervention(@Argument Long id) {
        return ficheRepo.findById(id).orElse(null);
    }

    @QueryMapping
    public List<FicheIntervention> fichesInterventions() {
        return ficheRepo.findAllByOrderByHorodatageDesc();
    }

    // ---------- SchemaMappings (champs imbriqués de Patient) ----------

    @SchemaMapping(typeName = "Patient", field = "constantesRecentes")
    public List<ConstanteVitale> constantesRecentes(Patient patient) {
        return constRepo.findByPatientIdOrderByHorodatageDesc(patient.getId());
    }

    @SchemaMapping(typeName = "Patient", field = "alertes")
    public List<Alerte> alertes(Patient patient) {
        return alerteRepo.findByPatientIdOrderByHorodatageDesc(patient.getId());
    }

    @SchemaMapping(typeName = "Patient", field = "traitementEnCours")
    public Traitement traitementEnCours(Patient patient) {
        return traitementRepo.findFirstByPatientIdOrderByIdDesc(patient.getId()).orElse(null);
    }

    @SchemaMapping(typeName = "Patient", field = "historiqueSoins")
    public List<ActeSoin> historiqueSoins(Patient patient) {
        return acteSoinRepo.findByPatientIdOrderByDateDesc(patient.getId());
    }

    @SchemaMapping(typeName = "ConstanteVitale", field = "patientId")
    public Long constantePatientId(ConstanteVitale constante) {
        return constante.getPatient() != null ? constante.getPatient().getId() : null;
    }

    @SchemaMapping(typeName = "Alerte", field = "patientId")
    public Long alertePatientId(Alerte alerte) {
        return alerte.getPatient() != null ? alerte.getPatient().getId() : null;
    }

    // ---------- Mutation ----------

    @MutationMapping
    public FicheIntervention enregistrerIntervention(@Argument FicheInterventionInput input) {
        Patient patient = patientRepo.findById(input.getPatientId())
                .orElseThrow(() -> new IllegalArgumentException("Patient introuvable : " + input.getPatientId()));

        LocalDateTime now = LocalDateTime.now();

        // Enregistre également l'alerte liée si fournie
        if (input.getTypeAlerte() != null) {
            Alerte alerte = Alerte.builder()
                    .patient(patient)
                    .type(input.getTypeAlerte())
                    .niveau(NiveauAlerte.CRITIQUE)
                    .message(input.getMessageAlerte() != null ? input.getMessageAlerte() : "Alerte critique détectée")
                    .horodatage(now)
                    .build();
            alerteRepo.save(alerte);
        }

        FicheIntervention fiche = FicheIntervention.builder()
                .patient(patient)
                .typeAlerte(input.getTypeAlerte())
                .messageAlerte(input.getMessageAlerte())
                .couvertureCnam(input.getCouvertureCnam())
                .droitsOuverts(input.getDroitsOuverts())
                .tauxRemboursement(input.getTauxRemboursement())
                .rdvUrgenceId(input.getRdvUrgenceId())
                .dateRdv(input.getDateRdv())
                .statut(input.getStatut() != null ? input.getStatut() : "OUVERTE")
                .resume(input.getResume())
                .horodatage(now)
                .build();

        return ficheRepo.save(fiche);
    }
}
