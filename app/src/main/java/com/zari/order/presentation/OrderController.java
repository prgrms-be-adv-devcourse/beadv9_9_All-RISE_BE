package com.zari.order.presentation;

import com.zari.common.auth.AuthUser;
import com.zari.common.auth.LoginUser;
import com.zari.common.response.ApiResponse;
import com.zari.order.application.OrderService;
import com.zari.order.application.dto.CreateOrderResult;
import com.zari.order.presentation.dto.CreateOrderRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "주문", description = "주문 관련 API")
@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @Operation(summary = "주문 생성", description = "장바구니에서 선택한 좌석으로 주문을 생성하고 주문 금액을 확정합니다.")
    @PostMapping
    public ApiResponse<CreateOrderResult> createOrder(
            @Parameter(hidden = true) @LoginUser AuthUser user,
            @Parameter(description = "주문 생성 멱등성 키", required = true)
                    @RequestHeader("Idempotency-Key")
                    String idempotencyKey,
            @Valid @RequestBody CreateOrderRequest request) {

        CreateOrderResult result =
                orderService.createOrder(request.toCommand(user.userId(), idempotencyKey));

        return ApiResponse.ok(result);
    }
}
