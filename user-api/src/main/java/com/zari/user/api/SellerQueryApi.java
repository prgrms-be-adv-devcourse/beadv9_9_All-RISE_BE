package com.zari.user.api;

import com.zari.user.api.dto.SellerInfo;
import java.util.Optional;

public interface SellerQueryApi {

    /**
     * 회원 ID로 판매자 ID와 상태를 찾는다. 판매자가 아니면 비어 있다.
     *
     * <p>공연 등록처럼 승인된 판매자만 쓰는 기능은 상태가 ACTIVE일 때만 허용한다. SUSPENDED일 때만 막으면 나중에 추가된 상태가 그대로 통과한다.
     */
    Optional<SellerInfo> findByUserId(Long userId);
}
