package com.zari.order.application.dto;

import java.util.List;

// userId는 인증 정보에서 가져온다.
public record AddCartItemCommand(Long userId, Long scheduleId, List<Long> scheduleSeatIds) {}
