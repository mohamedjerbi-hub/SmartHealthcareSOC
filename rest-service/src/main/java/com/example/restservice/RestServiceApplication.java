package com.example.restservice;

import com.example.restservice.model.*;
import com.example.restservice.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@SpringBootApplication
public class RestServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(RestServiceApplication.class, args);
    }

    // Chargement des données de démarrage
    @Bean
    CommandLineRunner initData(PatientRepository patientRepo,
                               RendezVousRepository rdvRepo,
                               OrdonnanceRepository ordonnanceRepo) {
        return args -> {
            // Patients de départ
            Patient p1 = new Patient(null, "CNAM-0001", "Ben Salah", "Ahmed", LocalDate.parse("1980-05-12"), "0601020304", "ahmed@example.com", "123 Rue A", "Cardiologie", "Cardiopathie", NiveauRisque.ELEVE);
            Patient p2 = new Patient(null, "CNAM-0002", "Trabelsi", "Meriem", LocalDate.parse("1985-08-22"), "0605060708", "meriem@example.com", "45 Bd B", "Endocrinologie", "Diabète", NiveauRisque.MOYEN);
            Patient p3 = new Patient(null, "CNAM-0003", "Gharbi", "Karim", LocalDate.parse("1975-01-15"), "0611121314", "karim@example.com", "78 Av C", "Pneumologie", "Insuffisance respiratoire", NiveauRisque.ELEVE);
            Patient p4 = new Patient(null, "CNAM-0004", "Jlassi", "Sana", LocalDate.parse("1990-03-30"), "0620212223", "sana@example.com", "9 Place D", "Cardiologie", "Hypertension", NiveauRisque.FAIBLE);
            Patient p5 = new Patient(null, "CNAM-0005", "Mansour", "Youssef", LocalDate.parse("1978-11-05"), "0630313234", "youssef@example.com", "12 Rue E", "Chirurgie", "Suivi post-opératoire", NiveauRisque.MOYEN);
            patientRepo.saveAll(List.of(p1, p2, p3, p4, p5));

            // RendezVous d'exemple calés sur des créneaux de 30 minutes exacts
            RendezVous r1 = new RendezVous(null, p1, "Dr. Smith", LocalDateTime.now().plusDays(1).withHour(10).withMinute(0).withSecond(0).withNano(0), "Contrôle", Statut.PLANIFIE);
            RendezVous r2 = new RendezVous(null, p2, "Dr. Jones", LocalDateTime.now().plusDays(2).withHour(14).withMinute(0).withSecond(0).withNano(0), "Suivi", Statut.PLANIFIE);
            rdvRepo.saveAll(List.of(r1, r2));

            // Ordonnances d'exemple
            Ordonnance o1 = new Ordonnance(null, p1, "Dr. Smith", LocalDate.now(), List.of("Paracétamol 500mg", "Ibuprofène 200mg"));
            Ordonnance o2 = new Ordonnance(null, p3, "Dr. Lee", LocalDate.now(), List.of("Ventoline 100µg"));
            ordonnanceRepo.saveAll(List.of(o1, o2));
        };
    }
}
