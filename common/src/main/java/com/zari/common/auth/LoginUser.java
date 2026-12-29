package com.zari.common.auth;

import io.swagger.v3.oas.annotations.Parameter;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러 파라미터에 붙이면 로그인한 회원을 넣어 준다. 로그인하지 않은 요청은 401로 끝난다.
 *
 * <p>예: {@code getCart(@LoginUser AuthUser user)}
 */
// 클라이언트가 보내는 값이 아니라서 Swagger 입력 칸에서 숨긴다
@Parameter(hidden = true)
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface LoginUser {}
