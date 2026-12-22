package com.smartaps.smartchat.repository;

import com.smartaps.smartchat.domain.Session;
import com.smartaps.smartchat.domain.Message;
import com.smartaps.smartchat.domain.Client;
import org.springframework.data.repository.CrudRepository;
import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.Query;

public interface MessageRepository extends CrudRepository<Message, Long> {
    Optional<Message> findByTwilioSid(String twilioSid);
    List<Message> findBySessionOrderByDateEnvoiAsc(Session session);
    List<Message> findByClientAndCanalOrderByDateEnvoiAscIdMessageAsc(Client client, String canal);

    @Query("select m from Message m order by m.dateEnvoi desc")
    List<Message> findAllByOrderByDateEnvoiDesc();
}
