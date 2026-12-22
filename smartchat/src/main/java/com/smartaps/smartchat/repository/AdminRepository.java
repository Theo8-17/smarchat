package com.smartaps.smartchat.repository;

import com.smartaps.smartchat.domain.Admin;
import org.springframework.data.repository.CrudRepository;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface AdminRepository extends CrudRepository<Admin, Long> {
    Optional<Admin> findByLogin(String login);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Admin a where a.idAdmin = :id")
    Optional<Admin> findForPasswordReset(@Param("id") Long id);
}
