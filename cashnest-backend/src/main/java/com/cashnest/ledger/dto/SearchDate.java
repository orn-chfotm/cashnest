package com.cashnest.ledger.dto;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.time.LocalDate;

/** A search date must be between 2000-01-01 and 2099-12-31; outside it is reported like a format error. */
@Documented
@Constraint(validatedBy = SearchDate.Validator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
public @interface SearchDate {

    String message() default "형식이 올바르지 않습니다.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<SearchDate, LocalDate> {

        private static final LocalDate MIN_DATE = LocalDate.of(2000, 1, 1);
        private static final LocalDate MAX_DATE = LocalDate.of(2099, 12, 31);

        @Override
        public boolean isValid(LocalDate value, ConstraintValidatorContext context) {
            return value == null || (!value.isBefore(MIN_DATE) && !value.isAfter(MAX_DATE));
        }
    }
}
