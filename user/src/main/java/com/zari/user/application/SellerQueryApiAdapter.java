package com.zari.user.application;

import com.zari.user.api.SellerQueryApi;
import com.zari.user.api.dto.SellerInfo;
import com.zari.user.domain.SellerRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
class SellerQueryApiAdapter implements SellerQueryApi {

    private final SellerRepository sellerRepository;

    @Override
    @Transactional(readOnly = true)
    public Optional<SellerInfo> findByUserId(Long userId) {
        return sellerRepository
                .findByUserId(userId)
                .map(seller -> new SellerInfo(seller.getId(), seller.getStatus()));
    }
}
