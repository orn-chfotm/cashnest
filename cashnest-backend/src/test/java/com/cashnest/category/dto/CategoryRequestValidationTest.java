package com.cashnest.category.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.category.domain.CategoryColor;
import com.cashnest.category.domain.CategoryIcon;
import com.cashnest.category.domain.CategoryType;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** P4, U1: DTO boundary values and the contract messages (the name is checked after trimming). */
class CategoryRequestValidationTest {

    private static final String NAME_REQUIRED = "카테고리 이름을 입력해주세요.";
    private static final String NAME_TOO_LONG = "카테고리 이름은 20자 이하로 입력해주세요.";

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private static CategoryCreateRequest create(String name) {
        return new CategoryCreateRequest(CategoryType.EXPENSE, name, CategoryColor.GRAY, CategoryIcon.TAG);
    }

    private static CategoryUpdateRequest update(String name) {
        return new CategoryUpdateRequest(name, CategoryColor.GRAY, CategoryIcon.TAG);
    }

    private static List<String> descriptions(Set<? extends ConstraintViolation<?>> violations) {
        return violations.stream().map(v -> v.getPropertyPath() + ": " + v.getMessage()).toList();
    }

    @ParameterizedTest
    @CsvSource({"1, true", "20, true", "21, false"})
    void createNameLength(int length, boolean valid) {
        assertThat(validator.validate(create("가".repeat(length))).isEmpty()).isEqualTo(valid);
    }

    @ParameterizedTest
    @CsvSource({"1, true", "20, true", "21, false"})
    void updateNameLength(int length, boolean valid) {
        assertThat(validator.validate(update("가".repeat(length))).isEmpty()).isEqualTo(valid);
    }

    @Test
    void twentyOneCharactersGiveTheTooLongMessage() {
        assertThat(descriptions(validator.validate(create("가".repeat(21))))).containsExactly("name: " + NAME_TOO_LONG);
        assertThat(descriptions(validator.validate(update("가".repeat(21))))).containsExactly("name: " + NAME_TOO_LONG);
    }

    @Test
    void nameIsCheckedAfterTrimmingSoTwentyTwoCharactersWithSpacesIsAccepted() {
        CategoryCreateRequest created = create(" " + "가".repeat(20) + " ");
        CategoryUpdateRequest updated = update(" " + "가".repeat(20) + " ");

        assertThat(validator.validate(created)).isEmpty();
        assertThat(validator.validate(updated)).isEmpty();
        assertThat(created.name()).isEqualTo("가".repeat(20));
        assertThat(updated.name()).isEqualTo("가".repeat(20));
    }

    @Test
    void twentyOneCharactersAfterTrimmingIsRejected() {
        assertThat(descriptions(validator.validate(create(" " + "가".repeat(21) + " "))))
                .containsExactly("name: " + NAME_TOO_LONG);
    }

    @ParameterizedTest
    @CsvSource(value = {"''", "'   '", "'\t'"})
    void blankNameGivesTheRequiredMessage(String name) {
        assertThat(descriptions(validator.validate(create(name)))).containsExactly("name: " + NAME_REQUIRED);
        assertThat(descriptions(validator.validate(update(name)))).containsExactly("name: " + NAME_REQUIRED);
    }

    @Test
    void nullNameGivesTheRequiredMessage() {
        assertThat(descriptions(validator.validate(create(null)))).containsExactly("name: " + NAME_REQUIRED);
        assertThat(descriptions(validator.validate(update(null)))).containsExactly("name: " + NAME_REQUIRED);
    }

    @Test
    void nullTypeColorAndIconGiveTheContractMessages() {
        assertThat(descriptions(validator.validate(
                new CategoryCreateRequest(null, "배달", CategoryColor.GRAY, CategoryIcon.TAG))))
                .containsExactly("type: 카테고리 유형을 선택해주세요.");
        assertThat(descriptions(validator.validate(
                new CategoryCreateRequest(CategoryType.EXPENSE, "배달", null, CategoryIcon.TAG))))
                .containsExactly("color: 색상을 선택해주세요.");
        assertThat(descriptions(validator.validate(
                new CategoryCreateRequest(CategoryType.EXPENSE, "배달", CategoryColor.GRAY, null))))
                .containsExactly("icon: 아이콘을 선택해주세요.");
        assertThat(descriptions(validator.validate(new CategoryUpdateRequest("배달", null, CategoryIcon.TAG))))
                .containsExactly("color: 색상을 선택해주세요.");
        assertThat(descriptions(validator.validate(new CategoryUpdateRequest("배달", CategoryColor.GRAY, null))))
                .containsExactly("icon: 아이콘을 선택해주세요.");
    }
}
