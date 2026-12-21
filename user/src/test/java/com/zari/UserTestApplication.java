package com.zari;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/** user 모듈에는 실행 앱이 없어서 테스트가 찾을 설정 클래스를 테스트에만 둔다. com.zari에 두어 common의 예외 처리도 함께 등록되게 한다. */
@SpringBootApplication
class UserTestApplication {}
