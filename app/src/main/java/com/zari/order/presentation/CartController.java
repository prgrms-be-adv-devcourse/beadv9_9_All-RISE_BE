package com.zari.order.presentation;

import com.zari.common.auth.AuthUser;
import com.zari.common.auth.LoginUser;
import com.zari.common.response.ApiResponse;
import com.zari.order.application.CartService;
import com.zari.order.application.dto.CartResult;
import com.zari.order.presentation.dto.AddCartItemRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Cart", description = "장바구니 API")
@RestController
@RequestMapping("/carts")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    // #38 장바구니 좌석 등록
    @Operation(summary = "장바구니 좌석 등록", description = "선택한 좌석을 선점하고 장바구니에 등록합니다.")
    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<List<CartResult.Added>> addCartItems(
            @LoginUser AuthUser user, @Valid @RequestBody AddCartItemRequest request) {
        List<CartResult.Added> result = cartService.addCartItems(request.toCommand(user.userId()));

        return ApiResponse.ok(result);
    }

    // #39 장바구니 조회
    @Operation(summary = "장바구니 조회", description = "장바구니의 좌석 정보, 선점 만료 여부 및 총금액을 조회합니다.")
    @GetMapping
    public ApiResponse<CartResult> getCart(@LoginUser AuthUser user) {
        CartResult result = cartService.getCart(user.userId());

        return ApiResponse.ok(result);
    }

    // #40 장바구니 좌석 삭제
    @Operation(summary = "장바구니 좌석 삭제", description = "선택한 장바구니 항목을 삭제하고 좌석 선점을 해제합니다.")
    @DeleteMapping("/items")
    public ApiResponse<Void> removeCartItems(
            @LoginUser AuthUser user,
            @RequestParam("cartItemIds") @NotEmpty List<@NotNull @Positive Long> cartItemIds) {
        cartService.removeCartItems(user.userId(), cartItemIds);

        return ApiResponse.ok();
    }
}
