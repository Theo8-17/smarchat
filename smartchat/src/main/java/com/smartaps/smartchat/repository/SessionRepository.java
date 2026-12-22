package com.smartaps.smartchat.repository;

import com.smartaps.smartchat.domain.Session;
import com.smartaps.smartchat.domain.Client;
import org.springframework.data.repository.CrudRepository;
import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SessionRepository extends CrudRepository<Session, Long> {
    Optional<Session> findByClientAndActiveTrue(Client client);
    List<Session> findAllByClientAndActiveTrue(Client client);
    @Query("select s from Session s where s.client = :client and s.active = true and coalesce(s.simulation, false) = :simulation")
    Optional<Session> findActiveForChannel(@Param("client") Client client, @Param("simulation") boolean simulation);
}
