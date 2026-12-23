# 테스트 (JUnit 5, Testcontainers)

- 실행: `cashnest-backend`에서 `./gradlew test`. Docker가 실행 중이어야 한다(Testcontainers). PA·PL의 test 증거는 이 명령의 종료 코드와 결과(테스트 수, 실패한 테스트 이름)다. 상세 결과는 `build/reports/tests/test/index.html`.
- DB를 쓰는 테스트는 `@SpringBootTest` + `@Import(TestcontainersConfiguration.class)`로 실제 PostgreSQL(`postgres:16-alpine`)에서 실행한다. 스택에 없는 DB(H2 등)는 쓰지 않는다. 프로파일은 지정하지 않는다(접속 정보는 `@ServiceConnection`이 넣고, `local` 전용 테스트 계정은 생기지 않는다).
- 필수 대상(세부 규칙은 링크한 문서를 따른다):
  1. DTO 제약의 경계값: [입력 검증의 테스트](../dto/03-validation.md)
  2. API 요청: 성공 응답, 잘못된 요청의 400, 인증이 필요한 API의 401, CSRF 헤더 없는 POST·PUT·DELETE의 403, 다른 사용자 리소스의 404([API 계약 §1](../../../docs/project/03-api-contract.md))
  3. 직접 작성한 쿼리와 projection의 실행 결과: [DTO record 규칙 3](../dto/01-record.md)
  4. `docs/project/`의 '필수 테스트' 항목(마이그레이션, 테스트 계정 등): 해당 topic에서 만든다

## 규칙 1. 인증·CSRF를 거치는 요청 테스트는 보안 필터를 적용한다

> ⚠ 검증 전: auth topic에서 아래 예제로 403·401이 실제로 나오는지 확인한 뒤 표기를 지운다.

✅ 올바른 예
```java
// user/controller/AuthControllerTest.java
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AuthControllerTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
    }

    @Test
    void loginWithoutCsrfHeaderReturnsForbidden() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "user@example.com", "password": "abcd1234!@#$"}
                                """))
                .andExpect(status().isForbidden());
    }
}
```

❌ 금지 예
```java
// ❌ 보안 필터 없이 만든 MockMvc: CSRF·인증 검사를 거치지 않아 403·401 테스트가 의미 없다
mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
```

보안과 무관한 응답 형식 테스트(예: `global/error/handler/NotFoundResponseTest`)는 필터 없이 만들어도 된다.
