package com.cashnest.category.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** DELETE /api/categories/{id}의 조회 조건. 옮길 카테고리는 MOVE일 때만 필수이고 MOVE일 때만 줄 수 있다. */
@CategoryDeleteQuery.ValidCombination
public record CategoryDeleteQuery(
        @Schema(description = "그 카테고리를 쓰는 거래의 처리 방법. 없으면 거래가 있을 때 삭제하지 않는다. "
                + "MOVE는 거래를 옮긴 뒤 삭제하고, DELETE는 거래를 함께 삭제한다(되돌릴 수 없다).",
                example = "MOVE")
        LedgerAction ledgerAction,

        @Schema(description = "거래를 옮길 카테고리 id. 같은 유형의 다른 카테고리여야 한다.", example = "7")
        Long targetCategoryId) {

    public enum LedgerAction {
        MOVE, DELETE
    }

    @Documented
    @Constraint(validatedBy = CombinationValidator.class)
    @Target(ElementType.TYPE)
    @Retention(RetentionPolicy.RUNTIME)
    public @interface ValidCombination {

        String message() default "";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    public static class CombinationValidator implements ConstraintValidator<ValidCombination, CategoryDeleteQuery> {

        @Override
        public boolean isValid(CategoryDeleteQuery query, ConstraintValidatorContext context) {
            boolean move = query.ledgerAction() == LedgerAction.MOVE;
            boolean hasTarget = query.targetCategoryId() != null;
            if (move == hasTarget) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(move
                            ? "거래를 옮길 카테고리를 선택해주세요."
                            : "거래를 옮길 때만 대상 카테고리를 지정할 수 있습니다.")
                    .addPropertyNode("targetCategoryId")
                    .addConstraintViolation();
            return false;
        }
    }
}
