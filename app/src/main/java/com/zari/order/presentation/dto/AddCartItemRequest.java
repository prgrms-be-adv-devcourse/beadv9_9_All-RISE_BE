package com.zari.order.presentation.dto;

import com.zari.order.application.dto.AddCartItemCommand;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

public record AddCartItemRequest(

    @NotNull(message = "회차 ID는 필수입니다.")
    @Positive(message = "회차 ID는 양수여야 합니다.")
    Long scheduleId,

    @NotEmpty(message = "좌석을 선택해주세요.")
    List<@NotNull @Positive Long> scheduleSeatIds
) {

    // HTTP 요청 데이터를 서비스 계층에서 사용하는 Command로 변환
    public AddCartItemCommand toCommand(Long userId) {
        return new AddCartItemCommand(userId, scheduleId, scheduleSeatIds);
    }
}
