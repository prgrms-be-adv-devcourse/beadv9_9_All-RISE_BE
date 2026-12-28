package com.zari.order.presentation;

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
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

@Tag(name = "Cart", description = "장바구니 API")
@RestController
@RequestMapping("/carts")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    // #38 장바구니 좌석 등록
    @Operation(
        summary = "장바구니 좌석 등록",
        description = "선택한 좌석을 선점하고 장바구니에 등록합니다."
    )
    @PostMapping("/items")
    public ResponseEntity<List<CartResult.Added>> addCartItems(
        @AuthenticationPrincipal Long userId,
        @Valid @RequestBody AddCartItemRequest request
    ) {
        List<CartResult.Added> result =
            cartService.addCartItems(request.toCommand(userId));

        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    // #39 장바구니 조회
    @Operation(
        summary = "장바구니 조회",
        description = "장바구니의 좌석 정보, 선점 만료 여부 및 총금액을 조회합니다."
    )
    @GetMapping
    public ResponseEntity<CartResult> getCart(
        @AuthenticationPrincipal Long userId
    ) {
        CartResult result = cartService.getCart(userId);

        return ResponseEntity.ok(result);
    }

    // #40 장바구니 좌석 삭제
    @Operation(
        summary = "장바구니 좌석 삭제",
        description = "선택한 장바구니 항목을 삭제하고 좌석 선점을 해제합니다."
    )
    @DeleteMapping("/items")
    public ResponseEntity<Void> removeCartItems(
        Long userId,
        @RequestParam("cartItemIds")
        @NotEmpty List<@NotNull @Positive Long> cartItemIds
    ) {
        cartService.removeCartItems(userId, cartItemIds);

        return ResponseEntity.noContent().build();
    }
}
