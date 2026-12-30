package com.zari.order.application.port;

import java.util.Map;
import java.util.Set;

public interface SellerPort {

    // 판매자 ID를 기준으로 상호명 일괄 조회
    Map<Long, String> findSellerNames(Set<Long> sellerIds);
}
