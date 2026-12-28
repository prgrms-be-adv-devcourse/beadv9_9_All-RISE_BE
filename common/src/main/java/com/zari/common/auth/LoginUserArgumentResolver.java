package com.zari.common.auth;

import com.zari.common.exception.BusinessException;
import com.zari.common.exception.CommonErrorCode;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

class LoginUserArgumentResolver implements HandlerMethodArgumentResolver {

    /** 로그인을 확인한 필터가 AuthUser를 담는 자리. 확인하는 방식이 바뀌어도 여기에 담기만 하면 컨트롤러는 그대로다. */
    static final String ATTRIBUTE = AuthUser.class.getName();

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        // 둘 중 하나만 맞아도 맡는다. 넘기면 Spring이 쿼리 파라미터로 값을 채워서 남의 회원 ID를 넣을 수 있다
        return parameter.hasParameterAnnotation(LoginUser.class)
                || parameter.getParameterType().equals(AuthUser.class);
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest,
            WebDataBinderFactory binderFactory) {
        Object user = webRequest.getAttribute(ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
        if (user == null) {
            throw new BusinessException(CommonErrorCode.AUTHENTICATION_FAILED);
        }
        return user;
    }
}
