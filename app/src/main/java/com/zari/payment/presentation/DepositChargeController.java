package com.zari.payment.presentation;

import com.zari.common.auth.AuthUser;
import com.zari.common.auth.LoginUser;
import com.zari.common.response.ApiResponse;
import com.zari.payment.application.DepositChargeConfirmInfo;
import com.zari.payment.application.DepositChargeConfirmService;
import com.zari.payment.application.DepositChargeInfo;
import com.zari.payment.application.DepositChargeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/wallet/charges")
@RequiredArgsConstructor
public class DepositChargeController {

    private final DepositChargeService depositChargeService;
    private final DepositChargeConfirmService depositChargeConfirmService;

    @PostMapping
    public ApiResponse<DepositChargeResponse> request(
            @LoginUser AuthUser user, @Valid @RequestBody DepositChargeRequest request) {
        DepositChargeInfo info = depositChargeService.request(user.userId(), request.amount());
        return ApiResponse.ok(DepositChargeResponse.from(info));
    }

    @PostMapping("/{chargeId}/confirm")
    public ApiResponse<DepositChargeConfirmResponse> confirm(
            @LoginUser AuthUser user,
            @PathVariable Long chargeId,
            @Valid @RequestBody DepositChargeConfirmRequest request) {
        DepositChargeConfirmInfo info =
                depositChargeConfirmService.confirm(
                        user.userId(),
                        chargeId,
                        request.paymentKey(),
                        request.chargeNumber(),
                        request.amount());
        return ApiResponse.ok(DepositChargeConfirmResponse.from(info));
    }
}
