package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.category.domain.Category;
import jakarta.persistence.CascadeType;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * L8: 의존 방향(ledger는 category와 global을 쓸 수 있고 ledger를 쓰는 곳은 없다)과 entity의 모양
 * (userId는 Long, category는 LAZY ManyToOne, tags는 orphanRemoval 컬렉션, repository).
 */
class LedgerStructureTest {

    private static final Path MAIN = Path.of("src/main/java/com/cashnest");

    private static List<Path> javaFilesIn(String packagePath) throws IOException {
        try (Stream<Path> files = Files.walk(MAIN.resolve(packagePath))) {
            return files.filter(path -> path.toString().endsWith(".java")).toList();
        }
    }

    private static List<String> importsOf(Path file) throws IOException {
        return Files.readAllLines(file).stream().filter(line -> line.startsWith("import ")).toList();
    }

    private static Class<?> load(String name) throws ClassNotFoundException {
        return Class.forName("com.cashnest.ledger." + name);
    }

    /** category, user, global은 ledger를 import하지 않는다(handler 인터페이스는 category 쪽에 있다). */
    @Test
    void nothingOutsideLedgerImportsLedger() throws IOException {
        for (String packagePath : List.of("category", "user", "global")) {
            for (Path file : javaFilesIn(packagePath)) {
                assertThat(Files.readString(file)).as(file.toString()).doesNotContain("com.cashnest.ledger");
            }
        }
    }

    /** ledger는 category와 global만 import한다(user, statistics는 import하지 않는다). */
    @Test
    void ledgerImportsOnlyCategoryAndGlobal() throws IOException {
        List<Path> files = javaFilesIn("ledger");

        assertThat(files).isNotEmpty();
        for (Path file : files) {
            for (String line : importsOf(file)) {
                if (line.contains(" com.cashnest.")) {
                    assertThat(line).as(file.toString()).matches(
                            "import (static )?com\\.cashnest\\.(ledger|category|global)\\..*;");
                }
            }
        }
    }

    @Test
    void ledgerEntityHoldsUserIdAndALazyCategoryReference() throws Exception {
        Class<?> ledger = load("domain.Ledger");

        Field userId = ledger.getDeclaredField("userId");
        assertThat(userId.getType()).isEqualTo(Long.class);
        Field category = ledger.getDeclaredField("category");
        assertThat(category.getType()).isEqualTo(Category.class);
        assertThat(category.getAnnotation(ManyToOne.class).fetch()).isEqualTo(FetchType.LAZY);
        assertThat(category.getAnnotation(JoinColumn.class).name()).isEqualTo("category_id");
        assertThat(Arrays.stream(ledger.getDeclaredFields()).map(Field::getName)).doesNotContain("categoryId");
    }

    /** 데이터 모델 5절: 연결 컬렉션은 cascade ALL에 orphanRemoval이며 replaceTags(List)로 바꾼다. */
    @Test
    void ledgerOwnsItsTagLinksThroughAnOrphanRemovalCollection() throws Exception {
        Class<?> ledger = load("domain.Ledger");

        Field links = Arrays.stream(ledger.getDeclaredFields())
                .filter(field -> field.isAnnotationPresent(OneToMany.class)).findFirst()
                .orElseThrow(() -> new AssertionError("Ledger has no @OneToMany link collection"));
        OneToMany mapping = links.getAnnotation(OneToMany.class);
        assertThat(mapping.mappedBy()).isEqualTo("ledger");
        assertThat(mapping.orphanRemoval()).isTrue();
        assertThat(mapping.cascade()).containsExactly(CascadeType.ALL);
        assertThat(links.getType()).isEqualTo(List.class);

        Method replaceTags = Arrays.stream(ledger.getDeclaredMethods())
                .filter(method -> method.getName().equals("replaceTags")).findFirst()
                .orElseThrow(() -> new AssertionError("Ledger has no replaceTags method"));
        assertThat(replaceTags.getParameterTypes()).containsExactly(List.class);
    }

    @Test
    void tagAndLedgerTagEntitiesExistWithAUserIdOnTag() throws Exception {
        Class<?> tag = load("domain.Tag");
        Class<?> ledgerTag = load("domain.LedgerTag");

        assertThat(tag.getDeclaredField("userId").getType()).isEqualTo(Long.class);
        assertThat(tag.getDeclaredField("name").getType()).isEqualTo(String.class);
        assertThat(ledgerTag.getDeclaredField("ledger").getType()).isEqualTo(load("domain.Ledger"));
        assertThat(ledgerTag.getDeclaredField("tag").getType()).isEqualTo(tag);
    }

    /** repository 규칙: JPA repository, 부모 없는 QueryDSL 인터페이스와 그 Impl, 태그 repository. */
    @Test
    void repositoriesFollowTheRepositoryRules() throws Exception {
        Class<?> ledgerRepository = load("repository.LedgerRepository");
        Class<?> queryRepository = load("repository.LedgerQueryRepository");
        Class<?> queryRepositoryImpl = load("repository.LedgerQueryRepositoryImpl");
        Class<?> tagRepository = load("repository.TagRepository");

        assertThat(ledgerRepository.isInterface()).isTrue();
        assertThat(tagRepository.isInterface()).isTrue();
        assertThat(ledgerRepository.getInterfaces()).extracting(Class::getSimpleName).containsExactly("JpaRepository");
        assertThat(tagRepository.getInterfaces()).extracting(Class::getSimpleName).containsExactly("JpaRepository");
        assertThat(queryRepository.isInterface()).isTrue();
        assertThat(queryRepository.getInterfaces()).isEmpty();
        assertThat(queryRepositoryImpl.getInterfaces()).containsExactly(queryRepository);
    }

    @Test
    void exceptionCodesAreDeclaredWithTheContractValues() throws Exception {
        Class<?> codes = load("code.LedgerExceptionCode");

        assertThat(codes.isEnum()).isTrue();
        assertThat(Arrays.stream(codes.getEnumConstants()).map(Object::toString))
                .containsExactlyInAnyOrder("LEDGER_NOT_FOUND", "LEDGER_CATEGORY_TYPE_MISMATCH");
    }
}
