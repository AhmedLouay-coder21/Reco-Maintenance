package com.Reco.backend.repository;

import com.Reco.backend.model.Discount;
import com.Reco.backend.model.DiscountRedemption;
import com.Reco.backend.model.Order;
import com.Reco.backend.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DiscountRedemptionRepository extends JpaRepository<DiscountRedemption, Long> {

    Optional<DiscountRedemption> findByDiscountAndUser(Discount discount, User user);

    List<DiscountRedemption> findByOrder(Order order);

    long countByDiscount(Discount discount);
}
