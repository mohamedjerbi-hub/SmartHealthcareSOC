package com.example.graphqlservice.repository;

import com.example.graphqlservice.model.ConstanteVitale;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ConstanteVitaleRepository extends JpaRepository<ConstanteVitale, Long> {
    List<ConstanteVitale> findByPatientIdOrderByHorodatageDesc(Long patientId);
}
