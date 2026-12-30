package com.zari.payment.presentation;

import com.zari.common.auth.AuthUser;
import com.zari.common.auth.LoginUser;
import com.zari.common.response.ApiResponse;
import com.zari.payment.application.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/wallet")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;

    @GetMapping("/balance")
    public ApiResponse<WalletBalanceResponse> getBalance(@LoginUser AuthUser user) {
        return ApiResponse.ok(WalletBalanceResponse.from(walletService.getBalance(user.userId())));
    }
}
