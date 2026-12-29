package com.zari.performance.presentation;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("local & !dev & !prod")
class LocalSellerIdProvider implements SellerIdProvider {
    @Override
    public Seller currentSeller() {
        return new Seller(1L, true);
    }
}
