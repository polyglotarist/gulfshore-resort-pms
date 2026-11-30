package com.gulfshore.pms.repository;

import com.gulfshore.pms.entity.Guest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface GuestRepository extends JpaRepository<Guest, Long> {

    boolean existsByEmailIgnoreCase(String email);

    Optional<Guest> findByEmailIgnoreCase(String email);

    @Query("""
        select g from Guest g
        where lower(g.lastName) like lower(concat('%', :q, '%'))
           or lower(g.firstName) like lower(concat('%', :q, '%'))
           or lower(g.email) like lower(concat('%', :q, '%'))
        """)
    Page<Guest> search(@Param("q") String query, Pageable pageable);
}
