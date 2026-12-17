package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * K8 and K9: the handler interface lives in category and is implemented by ledger, and the old transaction names are
 * gone from the category code (the constraint name is fk_ledgers_category).
 */
class CategoryUsageHandlerStructureTest {

    private static final Path CATEGORY_MAIN = Path.of("src/main/java/com/cashnest/category");

    @Test
    void handlerInterfaceIsDeclaredInCategoryAndImplementedByLedger() throws Exception {
        Class<?> handler = Class.forName("com.cashnest.category.service.CategoryUsageHandler");
        Class<?> implementation = Class.forName("com.cashnest.ledger.service.LedgerCategoryUsageHandler");

        assertThat(handler.isInterface()).isTrue();
        assertThat(handler.isAssignableFrom(implementation)).isTrue();
        assertThat(Arrays.stream(handler.getDeclaredMethods()).map(Method::getName))
                .containsExactlyInAnyOrder("countLedgers", "moveLedgers", "deleteLedgers");
        assertThat(handler.getDeclaredMethod("countLedgers", Long.class, Long.class).getReturnType())
                .isEqualTo(long.class);
        assertThat(handler.getDeclaredMethod("deleteLedgers", Long.class, Long.class).getReturnType())
                .isEqualTo(long.class);
    }

    @Test
    void categoryCodeNamesTheLedgersForeignKeyAndKeepsTheOldNameOut() throws IOException {
        String service = Files.readString(CATEGORY_MAIN.resolve("service/CategoryService.java"));

        assertThat(service).contains("LEDGER_FK").contains("\"fk_ledgers_category\"");
        assertThat(service).doesNotContain("TRANSACTION_FK").doesNotContain("fk_transactions_category");
    }

    @Test
    void categoryMainCodeNeverImportsLedger() throws IOException {
        try (Stream<Path> files = Files.walk(CATEGORY_MAIN)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                assertThat(Files.readString(file)).as(file.toString()).doesNotContain("com.cashnest.ledger");
            }
        }
    }
}
