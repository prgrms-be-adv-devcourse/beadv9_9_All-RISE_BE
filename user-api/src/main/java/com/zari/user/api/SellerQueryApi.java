package com.zari.user.api;

import com.zari.user.api.dto.SellerInfo;
import java.util.Optional;

public interface SellerQueryApi {

    // 판매자가 아니면 빈 값. 공연 등록은 ACTIVE일 때만 허용 (SUSPENDED만 막으면 나중에 추가된 상태가 통과됨)
    Optional<SellerInfo> findByUserId(Long userId);
}
