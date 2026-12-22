package com.smartaps.smartchat.repository;

import com.smartaps.smartchat.domain.Otp;
import com.smartaps.smartchat.domain.Client;
import org.springframework.data.repository.CrudRepository;
import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OtpRepository extends CrudRepository<Otp, Long> {
    // Pour vérifier un code valide non encore utilisé
    Optional<Otp> findByClientAndCodeAndUtiliseFalse(Client client, String code);
    List<Otp> findAllByClientAndUtiliseFalse(Client client);
    @Query("select o from Otp o where o.client = :client and o.utilise = false and coalesce(o.simulation, false) = :simulation")
    List<Otp> findUnusedForChannel(@Param("client") Client client, @Param("simulation") boolean simulation);
}
