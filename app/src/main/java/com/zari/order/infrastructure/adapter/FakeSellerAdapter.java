package com.zari.order.infrastructure.adapter;

import com.zari.order.application.port.SellerPort;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile({"local", "test"})
public class FakeSellerAdapter implements SellerPort {

    // 판매자 ID별 임시 상호명 반환
    @Override
    public Map<Long, String> findSellerNames(Set<Long> sellerIds) {
        return sellerIds.stream()
                .collect(Collectors.toMap(sellerId -> sellerId, sellerId -> "테스트 판매자 " + sellerId));
    }
}
