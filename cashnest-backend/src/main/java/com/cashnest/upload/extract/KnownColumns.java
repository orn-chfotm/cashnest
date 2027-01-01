package com.cashnest.upload.extract;

import com.cashnest.upload.file.SheetRow;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/** 서버가 아는 열 제목으로 머리글과 열을 정하고, 못 정한 항목에만 AI의 답을 채운다. */
final class KnownColumns {

    private enum Item { DATE, AMOUNT, WITHDRAWAL, DEPOSIT, MEMO, PAYMENT_METHOD, EXCLUDED }

    private static final String SPLIT = "WITHDRAWAL_DEPOSIT";
    // 줄바꿈, 전각 공백, NBSP까지 공백으로 본다
    private static final Pattern SPACE = Pattern.compile("(?U)\\s+");
    private static final String WON_SUFFIX = "(원)";
    private static final Map<String, Item> TITLES = titles();
    private static final ColumnsAnswer NOTHING =
            new ColumnsAnswer(null, null, null, null, null, null, null, null, null, null, null, null);

    private final List<SheetRow> sample;
    /** 확정한 머리글. 확정하지 못했으면 null */
    private final Header confirmed;

    private KnownColumns(List<SheetRow> sample, Header confirmed) {
        this.sample = sample;
        this.confirmed = confirmed;
    }

    /** @param sample 머리글을 찾을 앞쪽 행 */
    static KnownColumns of(List<SheetRow> sample) {
        Header confirmed = sample.stream()
                .map(Header::of)
                .filter(header -> header.isSingleAmount() || header.isSplit())
                .findFirst()
                .orElse(null);
        return new KnownColumns(sample, confirmed);
    }

    /** 출금·입금 기준과 메모 열까지 정했으면 AI에 열을 묻지 않는다. */
    boolean needsAnswer() {
        return confirmed == null || !confirmed.isSplit() || confirmed.only(Item.MEMO) == null;
    }

    /**
     * 실제로 읽을 열을 만든다. 버린 답과 없는 값은 null이다.
     *
     * @param answer AI의 답. 묻지 않았으면 null
     * @param width 읽은 전체 행의 표 너비
     */
    ColumnsAnswer resolve(ColumnsAnswer answer, int width) {
        return confirmed == null ? fromAnswer(answer) : fromTitles(answer, width);
    }

    // 머리글을 확정하지 못하면 AI의 답을 쓰고, 날짜 열만 제목으로 채운다
    private ColumnsAnswer fromAnswer(ColumnsAnswer answer) {
        Header header = sample.stream()
                .filter(row -> Objects.equals(row.rowNumber(), answer.headerRow()))
                .map(Header::of)
                .findFirst()
                .orElseGet(() -> new Header(0, Map.of(), Set.of()));
        ColumnsAnswer used = header.clean(answer);
        String date = used.dateColumn() != null ? used.dateColumn() : header.only(Item.DATE);
        return new ColumnsAnswer(used.headerRow(), date, used.amountColumn(), used.typeColumn(), used.memoColumn(),
                used.paymentMethodColumn(), used.typeRule(), used.incomeValues(), used.expenseValues(),
                used.withdrawalColumn(), used.depositColumn(), used.negativeType());
    }

    private ColumnsAnswer fromTitles(ColumnsAnswer answer, int width) {
        // AI가 같은 머리글 행을 답하지 않았으면 답을 모두 버린다
        ColumnsAnswer used = answer != null && Objects.equals(confirmed.rowNumber(), answer.headerRow())
                ? confirmed.clean(answer) : NOTHING;
        String date = confirmed.only(Item.DATE);
        String amount = confirmed.only(Item.AMOUNT);
        String withdrawal = confirmed.only(Item.WITHDRAWAL);
        String deposit = confirmed.only(Item.DEPOSIT);
        String memo = confirmed.only(Item.MEMO);
        String paymentMethod = confirmed.only(Item.PAYMENT_METHOD);

        Set<String> decided = new HashSet<>();
        for (String column : new String[] {date, amount, withdrawal, deposit, memo, paymentMethod}) {
            if (column != null) {
                decided.add(column);
            }
        }
        return new ColumnsAnswer(confirmed.rowNumber(), date, amount, unless(decided, used.typeColumn()),
                memo != null ? memo : optional(decided, used.memoColumn(), width),
                paymentMethod != null ? paymentMethod : optional(decided, used.paymentMethodColumn(), width),
                confirmed.isSplit() ? SPLIT : singleAmountTypeRule(used, amount), used.incomeValues(),
                used.expenseValues(), withdrawal, deposit, used.negativeType());
    }

    // BE가 다른 항목으로 정한 열을 가리키는 답은 없는 값이다
    private static String unless(Set<String> decided, String column) {
        return decided.contains(column) ? null : column;
    }

    // 메모와 결제수단은 없어도 되므로 표 밖의 답은 파일을 실패시키지 않고 없는 값으로 본다
    private static String optional(Set<String> decided, String column, int width) {
        String free = unless(decided, column);
        return SpreadsheetTable.isInTable(free, width) ? free : null;
    }

    // 금액 열 하나일 때 AI의 기준에서 가져올 수 있는 것만 남긴다
    private static String singleAmountTypeRule(ColumnsAnswer used, String amount) {
        return switch (String.valueOf(used.typeRule())) {
            case "TYPE_COLUMN", "ALL_EXPENSE" -> used.typeRule();
            case "SIGN" -> amount.equals(used.amountColumn()) ? used.typeRule() : null;
            default -> null;
        };
    }

    private static Map<String, Item> titles() {
        Map<Item, List<String>> names = Map.of(
                Item.DATE, List.of("날짜", "거래일", "거래일자", "거래일시", "이용일", "이용일자", "이용일시", "승인일",
                        "승인일자", "승인일시", "사용일", "사용일자"),
                Item.AMOUNT, List.of("금액", "거래금액", "이용금액", "승인금액", "사용금액"),
                Item.WITHDRAWAL, List.of("출금", "출금액", "출금금액", "찾으신금액"),
                Item.DEPOSIT, List.of("입금", "입금액", "입금금액", "맡기신금액"),
                Item.MEMO, List.of("가맹점", "가맹점명", "이용가맹점", "이용가맹점명", "이용하신곳", "사용처", "내용",
                        "거래내용", "기재내용", "메모", "적요"),
                Item.PAYMENT_METHOD, List.of("결제수단", "결제카드", "카드명"),
                Item.EXCLUDED, List.of("잔액", "거래후잔액", "잔고", "카드번호", "승인번호", "거래시간", "이용시간",
                        "승인시간", "할부", "할부개월"));
        Map<String, Item> titles = new HashMap<>();
        names.forEach((item, list) -> list.forEach(name -> titles.put(name, item)));
        return titles;
    }

    /** 한 행을 머리글로 볼 때 아는 제목이 있는 열의 문자와 이름 열의 문자. */
    private record Header(int rowNumber, Map<Item, List<String>> columns, Set<String> nameColumns) {

        static Header of(SheetRow row) {
            Map<Item, List<String>> columns = new EnumMap<>(Item.class);
            Set<String> nameColumns = new HashSet<>();
            for (int i = 0; i < row.cells().size(); i++) {
                // 이름 제목은 공백이나 '(원)'을 떼지 않고 판정한다
                if (ColumnSample.isNameTitle(row.cells().get(i).strip())) {
                    nameColumns.add(ColumnSample.letters(i));
                }
                String title = SPACE.matcher(row.cells().get(i)).replaceAll("");
                if (title.endsWith(WON_SUFFIX)) {
                    title = title.substring(0, title.length() - WON_SUFFIX.length());
                }
                Item item = TITLES.get(title);
                if (item != null) {
                    columns.computeIfAbsent(item, key -> new ArrayList<>()).add(ColumnSample.letters(i));
                }
            }
            return new Header(row.rowNumber(), columns, nameColumns);
        }

        /** 그 항목의 제목이 정확히 하나일 때의 열. 아니면 null */
        String only(Item item) {
            List<String> found = columns.get(item);
            return found != null && found.size() == 1 ? found.get(0) : null;
        }

        boolean isSingleAmount() {
            return only(Item.DATE) != null && only(Item.AMOUNT) != null
                    && !columns.containsKey(Item.WITHDRAWAL) && !columns.containsKey(Item.DEPOSIT);
        }

        boolean isSplit() {
            return only(Item.DATE) != null && only(Item.WITHDRAWAL) != null && only(Item.DEPOSIT) != null
                    && !columns.containsKey(Item.AMOUNT);
        }

        /** 열 답에서 없는 값(빈 문자열, 글자 {@code "null"}), 항상 제외하는 열, 이름 열을 null로 바꾼다. */
        ColumnsAnswer clean(ColumnsAnswer answer) {
            return new ColumnsAnswer(answer.headerRow(), usable(answer.dateColumn()), usable(answer.amountColumn()),
                    usable(answer.typeColumn()), usable(answer.memoColumn()), usable(answer.paymentMethodColumn()),
                    answer.typeRule(), answer.incomeValues(), answer.expenseValues(),
                    usable(answer.withdrawalColumn()), usable(answer.depositColumn()), answer.negativeType());
        }

        private String usable(String column) {
            String value = AiText.nullIfNullText(column);
            if (value == null || value.isBlank() || nameColumns.contains(value)) {
                return null;
            }
            List<String> excluded = columns.get(Item.EXCLUDED);
            return excluded != null && excluded.contains(value) ? null : value;
        }
    }
}
