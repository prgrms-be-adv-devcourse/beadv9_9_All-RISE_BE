package com.zari.common;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/** common 모듈에는 실행 앱이 없어서 @WebMvcTest가 찾을 설정 클래스를 테스트에만 둔다. */
@SpringBootApplication
class CommonTestApplication {}
