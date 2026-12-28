package com.zari.common.ping;

import com.zari.common.auth.AuthUser;
import com.zari.common.auth.LoginUser;
import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import com.zari.common.response.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Profile("local")
@RestController
@RequestMapping("/api/ping")
public class PingController {

    @GetMapping
    public ApiResponse<String> ping(
            @RequestParam(defaultValue = "false") boolean fail,
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "count는 1 이상이어야 해요.")
                    int count) {
        if (fail) {
            throw new BusinessException(CommonErrorCode.INVALID_STATE);
        }
        return ApiResponse.ok("pong");
    }

    @GetMapping("/me")
    public ApiResponse<AuthUser> me(@LoginUser AuthUser user) {
        return ApiResponse.ok(user);
    }

    @PostMapping
    public ApiResponse<String> echo(@Valid @RequestBody PingRequest request) {
        return ApiResponse.ok(request.message());
    }

    public record PingRequest(@NotBlank(message = "message를 입력해 주세요.") String message) {}
}
