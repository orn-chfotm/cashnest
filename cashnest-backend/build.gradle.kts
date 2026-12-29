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
// querydsl-apt는 7.8.x 패치 릴리스가 없다. 7.8.1과 7.8.2는 런타임 모듈만 다시 배포했다
val querydslAptVersion = "7.8"
val jjwtVersion = "0.13.0"
val poiVersion = "6.0.1"
val commonsCsvVersion = "1.14.1"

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
    // 업로드의 엑셀·CSV 읽기. upload 패키지에서만 import한다
    implementation("org.apache.poi:poi-ooxml:$poiVersion")
    implementation("org.apache.commons:commons-csv:$commonsCsvVersion")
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
    // 테스트 전용 가짜 키. 시스템 속성이 .env import보다 우선하므로 테스트에서 실제 키를 쓰지 않는다
    systemProperty("JWT_SECRET", "test-only-jwt-secret-0123456789-abcdefghij")
    // 개발자 셸의 환경 변수가 테스트의 AI 구현을 바꾸지 않게 모의 구현으로 고정한다
    systemProperty("cashnest.ai.provider", "mock")
}
