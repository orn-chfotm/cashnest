package com.cashnest.category.dto;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Query of DELETE /api/categories/{id}. A target category is required for MOVE and allowed only for MOVE. */
@CategoryDeleteQuery.ValidCombination
public record CategoryDeleteQuery(LedgerAction ledgerAction, Long targetCategoryId) {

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
