package com.zari.order.infrastructure.persistence;

import com.zari.order.domain.entity.Cart;
import com.zari.order.domain.repository.CartRepository;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class CartRepositoryAdapter implements CartRepository {

    private final CartJpaRepository jpaRepository;

    public CartRepositoryAdapter(CartJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public Cart save(Cart cart) {
        return jpaRepository.save(cart);
    }

    @Override
    public Optional<Cart> findByUserId(Long userId) {
        return jpaRepository.findByUserId(userId);
    }
}
