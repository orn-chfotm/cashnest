# 생성자 주입과 Lombok 사용 범위

> 상위 문서: [BE 기술 스택 / 구조](../01-stack-and-structure.md) · `import`와 규칙에 무관한 코드는 생략했다(`// ...`).

## 규칙 요약
1. Spring Bean(controller, service, repository 구현, handler, filter, config 등)의 의존성은 생성자로 받는다. 필드는 `private final`이다.
2. 생성자가 필드에 값을 옮겨 담기만 하면 직접 쓰지 않고 클래스에 `@RequiredArgsConstructor`를 붙인다.
3. 필드 주입(`@Autowired` 필드)과 setter 주입은 쓰지 않는다. 테스트 클래스의 `@Autowired` 필드는 예외다([테스트](../test/01-test.md)).
4. 생성자 안에 검사·변환·객체 생성이 필요하거나, 파라미터에 `@Value`·`@Qualifier`가 필요하면 생성자를 직접 쓴다. 이때 `@RequiredArgsConstructor`는 붙이지 않는다.
5. Lombok은 `@RequiredArgsConstructor`(Spring Bean)와 `@NoArgsConstructor(access = AccessLevel.PROTECTED)`(Entity)만 쓴다. `@Getter`·`@Setter`·`@Data`·`@Builder`·`@AllArgsConstructor`·`@EqualsAndHashCode`·`@ToString`·`@Slf4j`는 쓰지 않는다. DTO record·예외 클래스·테스트 코드에는 Lombok을 쓰지 않는다.
6. Entity의 기본 생성자는 직접 쓰지 않고 `@NoArgsConstructor(access = AccessLevel.PROTECTED)`로 만든다. getter·정적 팩토리·수정 메서드는 직접 쓴다([Entity](../persistence/02-entity.md)).

---

## 규칙 1·2. private final 필드 + @RequiredArgsConstructor

✅ 올바른 예
```java
// user/controller/AuthController.java
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final AuthService authService;
    private final AuthCookieFactory cookies;
    private final CsrfCookieRepository csrfCookieRepository;

    // API 메서드 ...
}
```

❌ 금지 예
```java
// ❌ 값을 옮겨 담기만 하는 생성자를 직접 쓴다: @RequiredArgsConstructor로 대신한다
public AuthController(UserService userService, AuthService authService, AuthCookieFactory cookies,
                      CsrfCookieRepository csrfCookieRepository) {
    this.userService = userService;
    this.authService = authService;
    this.cookies = cookies;
    this.csrfCookieRepository = csrfCookieRepository;
}
```

`@RequiredArgsConstructor`는 `final` 필드(와 `@NonNull` 필드)만 파라미터로 받는 생성자를 만든다. `final`을 빠뜨린 필드는 생성자에 들어가지 않아 `null`로 남는다(컴파일 오류가 아니라 실행 중 NPE). 생성자가 하나뿐이므로 `@Autowired`를 붙이지 않아도 Spring이 이 생성자로 주입한다. `private static final` 상수는 생성자에 들어가지 않는다.

## 규칙 3. 필드 주입을 쓰지 않는다

❌ 금지 예
```java
@Service
public class LedgerService {

    @Autowired
    private LedgerRepository ledgerRepository; // final로 만들 수 없고, 테스트에서 new로 만들 때 주입할 방법이 없다
}
```

## 규칙 4. 생성자에 로직이 있으면 직접 쓴다

✅ 올바른 예
```java
// global/security/JwtTokenProvider.java
@Component
public class JwtTokenProvider {

    private final SecretKey key;
    private final Clock clock;

    // @Value 파라미터와 길이 검사가 있어 직접 쓴다
    public JwtTokenProvider(@Value("${cashnest.jwt.secret}") String secret, Clock clock) {
        // 검사 ...
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.clock = clock;
    }
}
```

❌ 금지 예
```java
// ❌ @Value를 필드에 두고 @RequiredArgsConstructor: Lombok이 @Value를 생성자 파라미터로 옮기지 않아 기동에 실패한다
@Component
@RequiredArgsConstructor
public class JwtTokenProvider {
    @Value("${cashnest.jwt.secret}")
    private final String secret;
}
```

`lombok.config`의 `lombok.copyableAnnotations` 설정으로 `@Qualifier`·`@Value`를 옮길 수 있지만 이 프로젝트는 쓰지 않는다. 해당 클래스는 생성자를 직접 쓴다.

## 규칙 5. Lombok 허용 목록은 두 어노테이션뿐

| 어노테이션 | 쓰는 곳 |
|---|---|
| `@RequiredArgsConstructor` | Spring Bean의 생성자 주입(규칙 2) |
| `@NoArgsConstructor(access = AccessLevel.PROTECTED)` | Entity의 기본 생성자(규칙 6) |

그 밖의 Lombok 어노테이션은 쓰지 않는다. 필요하면 CTO 제안으로 먼저 결정한다.

❌ 금지 예
```java
@Builder                                           // ❌ DTO는 record로 쓰고 Lombok을 붙이지 않는다([DTO record](../dto/01-record.md))
public record LedgerResponse(Long id) { }

@Service
@RequiredArgsConstructor
@Slf4j                                             // ❌ Logger는 직접 선언한다: private static final Logger log = LoggerFactory.getLogger(...)
public class LedgerService { }

@Component
@AllArgsConstructor                                // ❌ static이 아닌 모든 필드를 받는다. final이 아닌 필드까지 주입 대상이 된다
public class SecurityResponseWriter { }
```

## 규칙 6. Entity 기본 생성자는 @NoArgsConstructor(access = PROTECTED)

JPA(Hibernate)는 조회한 행으로 Entity를 만들 때 파라미터 없는 생성자를 쓴다. 이 생성자는 `protected`로 두어 밖에서 빈 객체를 만들지 못하게 한다([Entity](../persistence/02-entity.md) 규칙 1·2).

✅ 올바른 예
```java
// ledger/domain/Ledger.java
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Ledger extends BaseTimeEntity {

    // 필드 ...

    private Ledger(Long userId, Category category, CategoryType type,
                   long amount, LocalDate ledgerDate, String memo) {
        // 대입 ...
    }

    public static Ledger create(Long userId, Category category, CategoryType type,
                                long amount, LocalDate ledgerDate, String memo) {
        return new Ledger(userId, category, type, amount, ledgerDate, memo);
    }

    public Long getId() {                          // getter는 직접 쓴다
        return id;
    }
}
```

❌ 금지 예
```java
// ❌ 기본 생성자를 직접 쓴다: @NoArgsConstructor(access = AccessLevel.PROTECTED)로 대신한다
protected Ledger() {
}
```

```java
// ❌ access를 빠뜨림: public 기본 생성자가 생겨 new Ledger()로 필수 값이 빠진 객체를 만들 수 있다
@Entity
@NoArgsConstructor
public class Ledger extends BaseTimeEntity { }
```

```java
// ❌ Entity에 다른 Lombok 어노테이션
@Entity
@Getter                                            // ❌ getter는 직접 쓴다(컬렉션은 수정할 수 없는 뷰를 반환해야 한다. Entity 규칙 4)
@Setter                                            // ❌ public setter 금지(Entity 규칙 1)
@Builder                                           // ❌ 필수 값 없이 객체를 만들 수 있어 정적 팩토리(Entity 규칙 2)를 우회한다
@ToString                                          // ❌ LAZY 연관관계를 따라가 추가 조회·순환 참조가 생길 수 있다
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Ledger extends BaseTimeEntity { }
```

`@MappedSuperclass`인 `BaseTimeEntity`는 `abstract` 클래스라 직접 만들 수 없으므로 기본 생성자를 따로 두지 않는다(컴파일러가 만드는 기본 생성자를 쓴다).

## 의존성 선언
`build.gradle.kts`에 `compileOnly("org.projectlombok:lombok")`, `annotationProcessor("org.projectlombok:lombok")`. 버전은 Spring Boot BOM이 관리한다(1.18.48). 테스트 코드는 Lombok을 쓰지 않으므로 test 설정에는 넣지 않는다.
