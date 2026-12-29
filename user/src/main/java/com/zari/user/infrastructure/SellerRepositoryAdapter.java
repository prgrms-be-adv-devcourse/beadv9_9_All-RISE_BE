package com.zari.user.infrastructure;

import com.zari.user.domain.Seller;
import com.zari.user.domain.SellerRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class SellerRepositoryAdapter implements SellerRepository {

    private final SellerJpaRepository jpaRepository;

    @Override
    public Optional<Seller> findByUserId(Long userId) {
        return jpaRepository.findByUserId(userId);
    }
}
