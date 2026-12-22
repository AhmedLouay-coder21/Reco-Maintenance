package com.Reco.backend.repository;

import com.Reco.backend.model.Order;
import com.Reco.backend.model.OrderStatus;
import com.Reco.backend.model.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findAllByUser(User user);

    List<Order> findByUserAndStatus(User userQuery, OrderStatus status);

    Optional<Order> findFirstByUserAndStatusOrderByCreatedAtDescIdDesc(User user, OrderStatus status);

    List<Order> findByStatusAndCreatedAtBefore(OrderStatus status, Instant before);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM Order o WHERE o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    void deleteByUser(User user);
}