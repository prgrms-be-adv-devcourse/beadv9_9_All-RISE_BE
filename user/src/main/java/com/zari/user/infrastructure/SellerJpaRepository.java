package com.zari.user.infrastructure;

import com.zari.user.domain.Seller;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SellerJpaRepository extends JpaRepository<Seller, Long> {

    Optional<Seller> findByUserId(Long userId);
}
