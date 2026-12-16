package com.cashnest.category.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** D4: BE enums equal the fixed lists of data model section 4 (12 colors, 36 icons, 2 types). */
class CategoryEnumTest {

    @Test
    void typeHasIncomeAndExpenseOnly() {
        assertThat(Arrays.stream(CategoryType.values()).map(Enum::name).toList())
                .containsExactlyInAnyOrder("INCOME", "EXPENSE");
    }

    @Test
    void colorHasTheTwelveCodes() {
        assertThat(Arrays.stream(CategoryColor.values()).map(Enum::name).toList()).containsExactly(
                "RED", "ORANGE", "YELLOW", "LIME", "GREEN", "TEAL", "SKY", "BLUE", "INDIGO", "PURPLE", "PINK", "GRAY");
    }

    @Test
    void iconHasTheThirtySixCodes() {
        assertThat(Arrays.stream(CategoryIcon.values()).map(Enum::name).toList()).containsExactly(
                "UTENSILS", "COFFEE", "BUS", "HOUSE", "SHOPPING_BASKET", "HEART_PULSE", "CLAPPERBOARD",
                "SHOPPING_BAG", "BOOK_OPEN", "GIFT", "PIGGY_BANK", "ELLIPSIS", "WALLET", "BRIEFCASE", "HAND_COINS",
                "LANDMARK", "CAR", "FUEL", "TRAIN", "PLANE", "SMARTPHONE", "WIFI", "SHIRT", "SCISSORS", "GAMEPAD",
                "MUSIC", "DUMBBELL", "PILL", "BABY", "DOG", "BEER", "PIZZA", "RECEIPT", "CREDIT_CARD", "COINS", "TAG");
    }
}
