package com.example.graphqlservice.repository;

import com.example.graphqlservice.model.FicheIntervention;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface FicheInterventionRepository extends JpaRepository<FicheIntervention, Long> {
    List<FicheIntervention> findAllByOrderByHorodatageDesc();
}
