plugins {
    java
    id("org.springframework.boot") version "4.2.0"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.cashnest"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

val springAiVersion = "2.1.0"
val springdocVersion = "3.2.1"
val querydslVersion = "7.8.2"
// querydsl-apt has no 7.8.x patch release; 7.8.1 and 7.8.2 only republished runtime modules
val querydslAptVersion = "7.8"
val jjwtVersion = "0.13.0"

dependencyManagement {
    imports {
        mavenBom("org.springframework.ai:spring-ai-bom:$springAiVersion")
    }
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("io.jsonwebtoken:jjwt-api:$jjwtVersion")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:$jjwtVersion")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:$jjwtVersion")
    implementation("io.github.openfeign.querydsl:querydsl-jpa:$querydslVersion")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:$springdocVersion")
    // starter 없이 모듈만 쓴다. AI Bean은 ai 패키지의 설정 클래스가 직접 만든다
    implementation("org.springframework.ai:spring-ai-openai")
    runtimeOnly("org.postgresql:postgresql")

    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")
    annotationProcessor("io.github.openfeign.querydsl:querydsl-apt:$querydslAptVersion:jpa")
    annotationProcessor("jakarta.persistence:jakarta.persistence-api")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

tasks.withType<Test> {
    useJUnitPlatform()
    // fake key for tests only; system properties win over the .env import, so a real key is never used in tests
    systemProperty("JWT_SECRET", "test-only-jwt-secret-0123456789-abcdefghij")
    // 개발자 셸의 환경 변수가 테스트의 AI 구현을 바꾸지 않게 모의 구현으로 고정한다
    systemProperty("cashnest.ai.provider", "mock")
}
