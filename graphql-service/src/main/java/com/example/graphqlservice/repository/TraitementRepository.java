package com.example.graphqlservice.repository;

import com.example.graphqlservice.model.Traitement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface TraitementRepository extends JpaRepository<Traitement, Long> {
    Optional<Traitement> findFirstByPatientIdOrderByIdDesc(Long patientId);
}
