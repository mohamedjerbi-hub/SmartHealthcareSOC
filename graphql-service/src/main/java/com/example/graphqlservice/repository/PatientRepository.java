package com.example.graphqlservice.repository;

import com.example.graphqlservice.model.Patient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface PatientRepository extends JpaRepository<Patient, Long> {
    List<Patient> findByNiveauRisque(com.example.graphqlservice.model.NiveauRisque niveauRisque);
}

