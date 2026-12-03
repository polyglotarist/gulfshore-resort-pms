package com.gulfshore.pms.repository;

import com.gulfshore.pms.entity.Folio;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FolioRepository extends JpaRepository<Folio, Long> {

    @EntityGraph(attributePaths = "reservation")
    Optional<Folio> findByReservationId(Long reservationId);

    @Override
    @EntityGraph(attributePaths = "reservation")
    Optional<Folio> findById(Long id);
}
