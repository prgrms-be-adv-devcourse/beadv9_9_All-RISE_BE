package com.zari.payment.presentation;

import com.zari.common.auth.AuthUser;
import com.zari.common.auth.LoginUser;
import com.zari.common.response.ApiResponse;
import com.zari.payment.application.DepositChargeInfo;
import com.zari.payment.application.DepositChargeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/wallet/charges")
@RequiredArgsConstructor
public class DepositChargeController {

    private final DepositChargeService depositChargeService;

    @PostMapping
    public ApiResponse<DepositChargeResponse> request(
            @LoginUser AuthUser user, @Valid @RequestBody DepositChargeRequest request) {
        DepositChargeInfo info = depositChargeService.request(user.userId(), request.amount());
        return ApiResponse.ok(DepositChargeResponse.from(info));
    }
}
