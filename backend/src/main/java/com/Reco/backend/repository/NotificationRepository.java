package com.Reco.backend.repository;

import com.Reco.backend.model.Notification;
import com.Reco.backend.model.Order;
import com.Reco.backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByUserOrderByCreatedAtDesc(User user);

    List<Notification> findByUserAndReadFalseOrderByCreatedAtDesc(User user);

    long countByUserAndReadFalse(User user);

    @Modifying(flushAutomatically = true)
    @Query("UPDATE Notification n SET n.order = null WHERE n.order = :order")
    void detachOrder(@Param("order") Order order);

    void deleteByUser(User user);
}
