package com.zari.common.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.zari.common.response.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = GlobalExceptionHandlerTest.ErrorTestController.class)
@Import(GlobalExceptionHandlerTest.ErrorTestController.class)
class GlobalExceptionHandlerTest {

    @Autowired private MockMvc mockMvc;

    @Test
    @DisplayName("성공하면 200과 errNo 0, data를 보내고 errMsg는 보내지 않는다")
    void success() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/test-errors/ok"));

        // then
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.errNo").value(0))
                .andExpect(jsonPath("$.data").value("pong"))
                .andExpect(jsonPath("$.errMsg").doesNotExist());
    }

    @Test
    @DisplayName("BusinessException은 ErrorCode의 HTTP 상태, 번호, 문구로 응답한다")
    void businessException() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/test-errors/business"));

        // then
        result.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errNo").value(12))
                .andExpect(jsonPath("$.errMsg").value("요청한 정보를 찾을 수 없어요."))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    @DisplayName("BusinessException에 직접 쓴 문구가 있으면 그 문구로 응답한다")
    void businessExceptionWithMessage() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/test-errors/business-message"));

        // then
        result.andExpect(status().isConflict())
                .andExpect(jsonPath("$.errNo").value(15))
                .andExpect(jsonPath("$.errMsg").value("직접 쓴 문구예요."));
    }

    @Test
    @DisplayName("요청 본문 검증에 실패하면 400, errNo 11, 검증 문구로 응답한다")
    void invalidBody() throws Exception {
        // given
        MockHttpServletRequestBuilder request =
                post("/test-errors/body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"\"}");

        // when
        ResultActions result = mockMvc.perform(request);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errNo").value(11))
                .andExpect(jsonPath("$.errMsg").value("이름을 입력해 주세요."));
    }

    @Test
    @DisplayName("주소 값 검증에 실패하면 400, errNo 11, 검증 문구로 응답한다")
    void invalidParameter() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/test-errors/param").param("count", "0"));

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errNo").value(11))
                .andExpect(jsonPath("$.errMsg").value("1 이상이어야 해요."));
    }

    @Test
    @DisplayName("JSON을 읽을 수 없으면 400, errNo 101로 응답한다")
    void unreadableBody() throws Exception {
        // given
        MockHttpServletRequestBuilder request =
                post("/test-errors/body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": ");

        // when
        ResultActions result = mockMvc.perform(request);

        // then
        result.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errNo").value(101))
                .andExpect(jsonPath("$.errMsg").value("요청 내용을 다시 확인해 주세요."));
    }

    @Test
    @DisplayName("숫자 자리에 글자가 오면 400, errNo 101로 응답한다")
    void typeMismatch() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/test-errors/items/undefined"));

        // then
        result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errNo").value(101));
    }

    @Test
    @DisplayName("필수 값이 빠지면 400, errNo 101로 응답한다")
    void missingParameter() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/test-errors/required"));

        // then
        result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.errNo").value(101));
    }

    @Test
    @DisplayName("없는 주소면 404, errNo 101로 응답한다")
    void notFoundPath() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/test-errors/nowhere"));

        // then
        result.andExpect(status().isNotFound()).andExpect(jsonPath("$.errNo").value(101));
    }

    @Test
    @DisplayName("지원하지 않는 방식이면 405, errNo 101로 응답한다")
    void methodNotAllowed() throws Exception {
        // when
        ResultActions result = mockMvc.perform(post("/test-errors/ok"));

        // then
        result.andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", containsString("GET")))
                .andExpect(jsonPath("$.errNo").value(101));
    }

    @Test
    @DisplayName("지원하지 않는 본문 형식이면 415, Accept 헤더, errNo 101로 응답한다")
    void unsupportedMediaType() throws Exception {
        // given
        MockHttpServletRequestBuilder request =
                post("/test-errors/body").contentType(MediaType.TEXT_PLAIN).content("name");

        // when
        ResultActions result = mockMvc.perform(request);

        // then
        result.andExpect(status().isUnsupportedMediaType())
                .andExpect(header().exists("Accept"))
                .andExpect(jsonPath("$.errNo").value(101));
    }

    @Test
    @DisplayName("반환값 검증에 실패하면 서버 문제로 보고 500, errNo 500으로 응답한다")
    void invalidReturnValue() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/test-errors/return-value"));

        // then
        result.andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.errNo").value(500))
                .andExpect(jsonPath("$.errMsg").value("서비스에 문제가 생겼어요. 잠시 후 다시 시도해 주세요."));
    }

    @Test
    @DisplayName("IllegalArgumentException은 받지 않고 500, errNo 500으로 응답한다")
    void illegalArgument() throws Exception {
        // when
        ResultActions result = mockMvc.perform(get("/test-errors/illegal"));

        // then
        result.andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.errNo").value(500))
                .andExpect(jsonPath("$.errMsg").value("서비스에 문제가 생겼어요. 잠시 후 다시 시도해 주세요."));
    }

    @Test
    @DisplayName("500일 때 예외 메시지를 응답에 담지 않는다")
    void hideInternalMessage() throws Exception {
        // when
        String body =
                mockMvc.perform(get("/test-errors/illegal"))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        // then
        assertThat(body).doesNotContain("내부 정보");
    }

    @RestController
    @RequestMapping("/test-errors")
    static class ErrorTestController {

        @GetMapping("/ok")
        ApiResponse<String> ok() {
            return ApiResponse.ok("pong");
        }

        @GetMapping("/business")
        void business() {
            throw new BusinessException(CommonErrorCode.DATA_NOT_FOUND);
        }

        @GetMapping("/business-message")
        void businessMessage() {
            throw new BusinessException(CommonErrorCode.INVALID_STATE, "직접 쓴 문구예요.");
        }

        @PostMapping("/body")
        void body(@Valid @RequestBody NameRequest request) {}

        @GetMapping("/param")
        void param(@RequestParam @Min(value = 1, message = "1 이상이어야 해요.") int count) {}

        @GetMapping("/items/{id}")
        void item(@PathVariable Long id) {}

        @GetMapping("/required")
        void required(@RequestParam String name) {}

        @GetMapping("/return-value")
        @NotBlank
        String returnValue() {
            return "";
        }

        @GetMapping("/illegal")
        void illegal() {
            throw new IllegalArgumentException("내부 정보");
        }
    }

    record NameRequest(@NotBlank(message = "이름을 입력해 주세요.") String name) {}
}
