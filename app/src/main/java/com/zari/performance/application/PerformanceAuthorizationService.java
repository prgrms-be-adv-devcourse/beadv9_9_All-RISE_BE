package com.zari.performance.application;

import com.zari.common.auth.AuthUser;
import com.zari.common.auth.UserRole;
import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.user.api.SellerQueryApi;
import com.zari.user.api.dto.SellerInfo;
import com.zari.user.api.dto.SellerStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PerformanceAuthorizationService {
    private final SellerQueryApi sellers;

    public long requireActiveSellerId(AuthUser user) {
        if (user == null || user.userId() == null || user.role() != UserRole.SELLER) {
            throw new BusinessException(CommonErrorCode.NO_PERMISSION);
        }
        return sellers.findByUserId(user.userId())
                .filter(seller -> seller.status() == SellerStatus.ACTIVE)
                .map(SellerInfo::sellerId)
                .filter(id -> id > 0)
                .orElseThrow(() -> new BusinessException(CommonErrorCode.NO_PERMISSION));
    }
}
