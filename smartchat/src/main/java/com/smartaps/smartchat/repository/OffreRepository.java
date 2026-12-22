package com.smartaps.smartchat.repository;

import com.smartaps.smartchat.domain.Offre;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OffreRepository extends JpaRepository<Offre, Long> {
    boolean existsByNomIgnoreCase(String nom);
    boolean existsByNomIgnoreCaseAndIdOffreNot(String nom, Long idOffre);
}
