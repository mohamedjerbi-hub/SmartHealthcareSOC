package com.example.graphqlservice;

import com.example.graphqlservice.model.*;
import com.example.graphqlservice.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@SpringBootApplication
public class GraphqlServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(GraphqlServiceApplication.class, args);
    }

    // Initialise les données de départ cohérentes avec les autres services
    @Bean
    CommandLineRunner initData(PatientRepository patientRepo,
                               ConstanteVitaleRepository constRepo,
                               AlerteRepository alerteRepo,
                               TraitementRepository traitementRepo,
                               ActeSoinRepository acteSoinRepo) {
        return args -> {
            Patient p1 = patientRepo.save(Patient.builder()
                    .identifiantCnam("CNAM-0001").nom("Ben Salah").prenom("Ahmed")
                    .dateNaissance("1980-05-12").telephone("0601020304")
                    .email("ahmed@example.com").adresse("123 Rue A")
                    .serviceHospitalier("Cardiologie").pathologie("Cardiopathie")
                    .niveauRisque(NiveauRisque.ELEVE).build());

            Patient p2 = patientRepo.save(Patient.builder()
                    .identifiantCnam("CNAM-0002").nom("Trabelsi").prenom("Meriem")
                    .dateNaissance("1985-08-22").telephone("0605060708")
                    .email("meriem@example.com").adresse("45 Bd B")
                    .serviceHospitalier("Endocrinologie").pathologie("Diabète")
                    .niveauRisque(NiveauRisque.MOYEN).build());

            Patient p3 = patientRepo.save(Patient.builder()
                    .identifiantCnam("CNAM-0003").nom("Gharbi").prenom("Karim")
                    .dateNaissance("1975-01-15").telephone("0611121314")
                    .email("karim@example.com").adresse("78 Av C")
                    .serviceHospitalier("Pneumologie").pathologie("Insuffisance respiratoire")
                    .niveauRisque(NiveauRisque.ELEVE).build());

            Patient p4 = patientRepo.save(Patient.builder()
                    .identifiantCnam("CNAM-0004").nom("Jlassi").prenom("Sana")
                    .dateNaissance("1990-03-30").telephone("0620212223")
                    .email("sana@example.com").adresse("9 Place D")
                    .serviceHospitalier("Cardiologie").pathologie("Hypertension")
                    .niveauRisque(NiveauRisque.FAIBLE).build());

            Patient p5 = patientRepo.save(Patient.builder()
                    .identifiantCnam("CNAM-0005").nom("Mansour").prenom("Youssef")
                    .dateNaissance("1978-11-05").telephone("0630313234")
                    .email("youssef@example.com").adresse("12 Rue E")
                    .serviceHospitalier("Chirurgie").pathologie("Suivi post-opératoire")
                    .niveauRisque(NiveauRisque.MOYEN).build());

            LocalDateTime now = LocalDateTime.now();

            // 5 constantes récentes (une par patient)
            constRepo.saveAll(List.of(
                    ConstanteVitale.builder().patient(p1).frequenceCardiaque(85).spo2(95).temperature(37.2).chute(false).horodatage(now.minusMinutes(15)).build(),
                    ConstanteVitale.builder().patient(p2).frequenceCardiaque(75).spo2(97).temperature(36.8).chute(false).horodatage(now.minusMinutes(12)).build(),
                    ConstanteVitale.builder().patient(p3).frequenceCardiaque(90).spo2(91).temperature(38.0).chute(false).horodatage(now.minusMinutes(10)).build(),
                    ConstanteVitale.builder().patient(p4).frequenceCardiaque(68).spo2(98).temperature(36.6).chute(false).horodatage(now.minusMinutes(8)).build(),
                    ConstanteVitale.builder().patient(p5).frequenceCardiaque(72).spo2(96).temperature(37.1).chute(false).horodatage(now.minusMinutes(5)).build()
            ));

            // 2 alertes initiales
            alerteRepo.saveAll(List.of(
                    Alerte.builder().patient(p1).type(TypeAlerte.TACHYCARDIE).niveau(NiveauAlerte.CRITIQUE)
                            .message("Fréquence cardiaque élevée détectée (148 bpm)").horodatage(now.minusHours(2)).build(),
                    Alerte.builder().patient(p3).type(TypeAlerte.DETRESSE_RESPIRATOIRE).niveau(NiveauAlerte.CRITIQUE)
                            .message("Saturation SpO2 critique (< 90%)").horodatage(now.minusHours(1)).build()
            ));

            // 1 traitement en cours par patient
            traitementRepo.saveAll(List.of(
                    Traitement.builder().patient(p1).description("Suivi cardiologique intensif").medecin("Dr. Smith")
                            .dateDebut("2026-10-01").medicaments(List.of("Bisoprolol 5mg", "Aspirine 100mg")).build(),
                    Traitement.builder().patient(p2).description("Contrôle glycémique quotidien").medecin("Dr. Jones")
                            .dateDebut("2026-09-15").medicaments(List.of("Metformine 850mg", "Insuline glargine 10U")).build(),
                    Traitement.builder().patient(p3).description("Oxygénothérapie et bronchodilatateurs").medecin("Dr. Lee")
                            .dateDebut("2026-10-10").medicaments(List.of("Ventoline 100µg", "Symbicort")).build(),
                    Traitement.builder().patient(p4).description("Traitement antihypertenseur").medecin("Dr. Smith")
                            .dateDebut("2026-08-20").medicaments(List.of("Amlodipine 5mg")).build(),
                    Traitement.builder().patient(p5).description("Antibiothérapie et antalgiques post-op").medecin("Dr. Ben Ali")
                            .dateDebut("2026-11-01").medicaments(List.of("Amoxicilline 1g", "Paracétamol 1g")).build()
            ));

            // Quelques actes de soins initiaux
            acteSoinRepo.saveAll(List.of(
                    ActeSoin.builder().patient(p1).codeActe("CS").libelle("Consultation cardiologie").date(LocalDate.now().minusDays(10)).medecin("Dr. Smith").build(),
                    ActeSoin.builder().patient(p2).codeActe("B").libelle("Bilan glycémique").date(LocalDate.now().minusDays(5)).medecin("Dr. Jones").build(),
                    ActeSoin.builder().patient(p3).codeActe("K").libelle("Exploration fonctionnelle respiratoire").date(LocalDate.now().minusDays(2)).medecin("Dr. Lee").build()
            ));
        };
    }
}
