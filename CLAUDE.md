# Zari 백엔드

공연 조회, 좌석 예매, 주문, 결제, 티켓 교환, 정산을 제공하는 공연 예매 서비스 (데브코스 세미 프로젝트).
MVP 완성이 우선이다. 단순하게 시작해 필요한 복잡성만 더한다.

Java 21 / Spring Boot 4.1 / PostgreSQL 17 / Gradle (Groovy) / Testcontainers / Spotless / JaCoCo. 버전은 루트 `build.gradle`과 모듈별 `build.gradle` 기준.

## 모듈·패키지 구조
4개 모듈. 회원만 별도 모듈로 두고, 나머지 도메인은 `app`에 둔다. 모두 `app` 하나로 실행된다.

| 모듈 | 역할 |
|---|---|
| `common` | 여러 도메인이 같이 쓰는 기술 요소 (공통 응답, 예외, 설정). 도메인 로직 없음 |
| `user-api` | 다른 도메인에 공개하는 회원 코드 (인터페이스, DTO, 이벤트) |
| `user` | 회원 구현 |
| `app` | 실행 모듈 (`ZariApplication`, 설정 파일) + 공연, 좌석, 주문, 결제, 티켓, 정산 |

`app`은 `user`를 `runtimeOnly`로 의존한다. 다른 도메인은 `user-api`로만 회원 기능을 쓴다.

도메인 패키지 안에 계층을 둔다.
```
com.zari.{도메인}
├── api              다른 도메인에 공개하는 인터페이스, DTO, 이벤트
├── presentation     컨트롤러, 요청·응답 DTO
├── application      서비스, 유스케이스
├── domain           엔티티, 도메인 규칙, 리포지토리 인터페이스
└── infrastructure   JPA 리포지토리 구현, 외부 연동
```
회원의 `api`는 `user-api` 모듈(`com.zari.user.api`)에 있다.

도메인: 회원, 공연, 좌석, 주문, 결제, 티켓, 정산 (패키지 이름은 미정)

## 설계 원칙
- 비즈니스 규칙과 상태 변경은 해당 도메인 객체 안에 둔다
- 다른 도메인의 내부 구현을 직접 바꾸거나 우회하지 않는다. 도메인 간 JPA 연관관계는 최소화한다
- `common`에는 기술 요소만 둔다. 도메인 비즈니스 로직을 옮기지 않는다
- 요구사항에 없는 추상화, 디자인 패턴, 기술은 도입하지 않는다
- **미정:** 도메인 간 호출 방식, 로그인 사용자 정보 전달 방식, Redis 사용 여부. 필요한 작업이면 임의로 정하지 말고 먼저 확인한다

## 실행·빌드
```bash
cp .env.example .env                   # 값 채우기 (따옴표 쓰지 않기)
docker compose up -d                   # PostgreSQL
./gradlew bootRun                      # 프로필 미지정 시 local
./gradlew build                        # 포맷 검사 + 테스트 + 커버리지
./gradlew :app:test                    # 모듈별 테스트
./gradlew :app:test --tests "*ClassName"  # 특정 테스트 (app은 Docker 필요)
./gradlew spotlessApply                # 포맷 자동 수정
```
- 프로필: `application.yml`(공통), `local`, `test`, `prod`. 비밀값은 환경 변수로만 넣고, 변수를 추가하면 `.env.example`에도 반영한다
- `.env`는 레포 루트에 둔다. Spring과 Docker Compose가 같이 읽고, 루트나 `app/` 어디서 실행해도 읽힌다
- DB 계정은 컨테이너 최초 생성 시에만 만들어진다. 바꾸려면 `docker compose down -v`가 필요한데 데이터가 지워지므로 실행 전 확인받는다
- 테스트는 Gradle로 실행하면 `test` 프로필이 자동 적용되고 Testcontainers가 PostgreSQL을 띄운다
- DB를 쓰는 테스트는 해당 모듈에 두고 `@Import(TestcontainersConfiguration.class)`를 붙인다. 이 설정은 `app`과 `user`에 각자 있다 (서비스로 나눌 때 그대로 옮기기 위해)
- `common`, `user`에는 실행 앱이 없어서 테스트 전용 `CommonTestApplication`, `UserTestApplication`으로 테스트를 실행한다
- 커버리지 리포트: `{모듈}/build/reports/jacoco/test/html/index.html` (모듈별로 생성)

## 테스트 원칙
- 비즈니스 규칙을 구현·변경하면 테스트를 같이 작성한다. 실패 조건, 경계값, 상태 전이도 검증한다
- 동시성·트랜잭션이 걸린 기능(좌석 선점 등)은 실제 PostgreSQL에서 동시 요청 상황을 검증한다
- 테스트를 통과시키려고 검증 조건을 완화하지 않는다. 실행하지 않은 테스트를 통과했다고 보고하지 않는다

## 코드 스타일
- Google Java Style (AOSP: 들여쓰기 4칸, 한 줄 100자). Spotless가 `build`에서 검사한다
- 줄바꿈·인코딩 등 기본값은 `.editorconfig`를 따른다
- 주석은 무엇을 하는지가 아니라 왜 그렇게 했는지를 설명할 때 쓴다

## 작업 규칙
- 요청받은 범위만 수정하고, 끝나면 변경 내용·검증 결과·남은 문제를 보고한다
- 기존 API 계약과 도메인 간 계약을 임의로 바꾸지 않는다
- 의존성 추가나 공통 설정 변경이 필요하면 이유와 영향 범위를 먼저 설명한다
- 요구사항이나 설계가 불명확하면 확정하지 말고 묻는다. 코드·설정·문서가 서로 다르면 보고한다

## Git
- 브랜치: `{유형}/{이슈번호}-{작업명}` (예: `feature/31-seat_hold`). main → dev → 작업 브랜치
- 브랜치 유형: feature, fix, refactor, test, docs, chore, hotfix
- 커밋: `유형: 제목`. 유형은 대문자로 시작 (Feat, Fix, Docs, Style, Refactor, Test, Chore 등)
- 제목은 한글로 간결하게, 끝에 마침표 없음. 본문은 필요할 때만
- 커밋, push, PR 생성·머지는 명시적인 요청이 있을 때만 한다. 공유된 Git 이력은 바꾸지 않는다

## 지침 관리
- 팀 공통 지침은 이 파일, 개인 지침은 `CLAUDE.local.md`(커밋되지 않음)
- 확정되지 않은 설계나 제안을 팀 규칙으로 취급하지 않는다. 이 파일은 팀 합의 없이 수정하지 않는다
