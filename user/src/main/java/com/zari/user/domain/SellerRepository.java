package com.zari.user.domain;

import java.util.Optional;

public interface SellerRepository {

    Optional<Seller> findByUserId(Long userId);
}
