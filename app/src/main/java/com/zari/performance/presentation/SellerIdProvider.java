package com.zari.performance.presentation;

// 판매자 모듈 어댑터에서 로그인한 회원의 판매자 ID와 심사 결과를 함께 조회한다.
public interface SellerIdProvider {
    Seller currentSeller();

    record Seller(Long sellerId, boolean approved) {}
}
