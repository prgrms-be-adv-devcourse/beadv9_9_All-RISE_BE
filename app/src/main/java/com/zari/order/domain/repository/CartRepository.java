package com.zari.order.domain.repository;

import com.zari.order.domain.entity.Cart;
import java.util.Optional;

public interface CartRepository {

    Cart save(Cart cart);

    Optional<Cart> findByUserId(Long userId);
}
