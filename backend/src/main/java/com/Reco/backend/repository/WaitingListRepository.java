package com.Reco.backend.repository;

import com.Reco.backend.model.Product;
import com.Reco.backend.model.User;
import com.Reco.backend.model.WaitingListEntry;
import com.Reco.backend.model.WaitingListStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WaitingListRepository extends JpaRepository<WaitingListEntry, Long> {

    Optional<WaitingListEntry> findByUserAndProduct(User user, Product product);

    List<WaitingListEntry> findByUserOrderByCreatedAtDesc(User user);

    List<WaitingListEntry> findByProductAndStatusOrderByCreatedAtAscIdAsc(
            Product product, WaitingListStatus status);

    long countByProduct(Product product);

    void deleteByProduct(Product product);

    void deleteByUser(User user);
}
