package com.cashnest.upload.extract;

import com.cashnest.category.domain.CategoryType;
import com.cashnest.upload.domain.CandidateError;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.file.CellValueParser;
import com.cashnest.upload.file.LedgerValueReader;
import com.cashnest.upload.file.RowError;
import com.cashnest.upload.file.SheetRow;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** {@link KnownColumns}가 정리한 열을 실제 값으로 확인하고 다른 양식의 행을 후보로 바꾼다. 카테고리는 정하지 않는다. */
final class SpreadsheetTable {

    // 엑셀의 마지막 열(XFD)까지 세 글자면 된다
    private static final Pattern COLUMN = Pattern.compile("[A-Z]{1,3}");
    private static final int NONE = -1;

    private final ColumnsAnswer answer;
    private final boolean split;
    private final int date;
    private final int amount;
    private final int type;
    private final int memo;
    private final int paymentMethod;
    private final int withdrawal;
    private final int deposit;

    private SpreadsheetTable(ColumnsAnswer answer, int width) {
        this.answer = answer;
        this.split = "WITHDRAWAL_DEPOSIT".equals(answer.typeRule());
        this.date = position(answer.dateColumn(), width);
        this.amount = position(answer.amountColumn(), width);
        this.type = position(answer.typeColumn(), width);
        this.memo = position(answer.memoColumn(), width);
        this.paymentMethod = position(answer.paymentMethodColumn(), width);
        this.withdrawal = position(answer.withdrawalColumn(), width);
        this.deposit = position(answer.depositColumn(), width);
    }

    /**
     * 머리글 아래의 행을 후보로 바꾼다. 날짜와 금액이 모두 빈 행은 건너뛴다.
     *
     * @param sentRows 머리글을 찾는 앞쪽 행의 수. 머리글은 그 안에 있어야 한다
     * @return 머리글이나 열을 알아보지 못했으면 빈 값
     */
    static Optional<List<UploadCandidate>> read(List<SheetRow> rows, int sentRows, ColumnsAnswer answer) {
        Integer header = answer.headerRow();
        if (header == null || rows.stream().limit(sentRows).noneMatch(row -> row.rowNumber() == header)) {
            return Optional.empty();
        }
        int width = width(rows);
        // 유형 열은 없어도 유형만 비우면 되므로 확인하지 않는다
        boolean outOfRange = Stream.of(answer.dateColumn(), answer.amountColumn(), answer.memoColumn(),
                        answer.paymentMethodColumn(), answer.withdrawalColumn(), answer.depositColumn())
                .anyMatch(column -> column != null && position(column, width) == NONE);
        SpreadsheetTable table = new SpreadsheetTable(answer, width);
        if (outOfRange || !table.hasRequiredColumns()) {
            return Optional.empty();
        }
        List<SheetRow> data = rows.stream().filter(row -> row.rowNumber() > header).toList();
        if (!table.isReadable(data)) {
            return Optional.empty();
        }
        return Optional.of(data.stream().filter(table::isTransaction).map(table::candidate).toList());
    }

    /** 읽은 전체 행에서 가장 긴 행의 칸 수. */
    static int width(List<SheetRow> rows) {
        return rows.stream().mapToInt(row -> row.cells().size()).max().orElse(0);
    }

    /** 열 문자이고 표의 마지막 열을 넘지 않는지 확인한다. */
    static boolean isInTable(String letters, int width) {
        return position(letters, width) != NONE;
    }

    private static int position(String letters, int width) {
        if (letters == null || !COLUMN.matcher(letters).matches()) {
            return NONE;
        }
        int position = 0;
        for (int i = 0; i < letters.length(); i++) {
            position = position * 26 + letters.charAt(i) - 'A' + 1;
        }
        return position <= width ? position - 1 : NONE;
    }

    private static String cell(SheetRow row, int column) {
        return column != NONE && column < row.cells().size() ? row.cells().get(column).strip() : "";
    }

    // 실제로 쓰는 열은 있어야 하고 서로 달라야 한다. 쓰지 않는 열이 겹친 것은 따지지 않는다
    private boolean hasRequiredColumns() {
        int[] used = split ? new int[] {date, withdrawal, deposit} : new int[] {date, amount};
        return IntStream.of(used).noneMatch(column -> column == NONE)
                && IntStream.of(used).distinct().count() == used.length;
    }

    private Stream<String> amountCells(SheetRow row) {
        return split ? Stream.of(cell(row, withdrawal), cell(row, deposit)) : Stream.of(cell(row, amount));
    }

    private boolean isReadable(List<SheetRow> data) {
        return isMostlyReadable(data.stream().map(row -> cell(row, date)), CellValueParser::parseDate)
                && isMostlyReadable(data.stream().flatMap(this::amountCells), CellValueParser::parseAmount);
    }

    // 비어 있지 않은 값의 절반 넘게 읽혀야 한다. 값이 하나도 없으면 알아보지 못한 것이다
    private static boolean isMostlyReadable(Stream<String> values, Function<String, Optional<?>> parser) {
        List<String> filled = values.filter(value -> !value.isEmpty()).toList();
        long readable = filled.stream().filter(value -> parser.apply(value).isPresent()).count();
        return readable * 2 > filled.size();
    }

    private boolean isTransaction(SheetRow row) {
        return !cell(row, date).isEmpty() || amountCells(row).anyMatch(value -> !value.isEmpty());
    }

    private UploadCandidate candidate(SheetRow row) {
        List<RowError> errors = new ArrayList<>();
        LocalDate ledgerDate = LedgerValueReader.date(cell(row, date), errors);
        Money money = split ? splitMoney(row, errors) : singleMoney(row, errors);
        String memoValue = LedgerValueReader.memo(cell(row, memo), errors);
        String paymentValue = LedgerValueReader.paymentMethod(cell(row, paymentMethod), errors);
        return new UploadCandidate(row.rowNumber(), money.type(), ledgerDate, money.amount(), null, false, memoValue,
                paymentValue, errors.stream().map(e -> new CandidateError(e.field(), e.reason())).toList(), null);
    }

    private Money splitMoney(SheetRow row, List<RowError> errors) {
        String out = cell(row, withdrawal);
        String in = cell(row, deposit);
        boolean hasOut = isNonZero(out);
        boolean hasIn = isNonZero(in);
        if (hasOut && hasIn) {
            // 어느 쪽인지 알 수 없으므로 금액을 비워 입력을 받는다
            return new Money(LedgerValueReader.amount("", errors), null);
        }
        if (hasOut) {
            return new Money(LedgerValueReader.unsignedAmount(out, errors), CategoryType.EXPENSE);
        }
        if (hasIn) {
            return new Money(LedgerValueReader.unsignedAmount(in, errors), CategoryType.INCOME);
        }
        return new Money(LedgerValueReader.unsignedAmount(out.isEmpty() ? in : out, errors), null);
    }

    private static boolean isNonZero(String value) {
        return !value.isEmpty() && CellValueParser.parseAmount(value).map(parsed -> parsed != 0).orElse(true);
    }

    private Money singleMoney(SheetRow row, List<RowError> errors) {
        String value = cell(row, amount);
        return new Money(LedgerValueReader.unsignedAmount(value, errors), typeOf(row, value));
    }

    private CategoryType typeOf(SheetRow row, String amountValue) {
        Optional<Long> signed = CellValueParser.parseAmount(amountValue);
        boolean negative = signed.isPresent() && signed.get() < 0;
        return switch (String.valueOf(answer.typeRule())) {
            case "TYPE_COLUMN" -> typeByColumn(cell(row, type));
            case "SIGN" -> signed.isEmpty() || signed.get() == 0 ? null : typeBySign(negative);
            case "ALL_EXPENSE" -> negative ? null : CategoryType.EXPENSE;
            default -> null;
        };
    }

    // 수입과 지출 양쪽에 있거나 어느 쪽에도 없는 값은 정하지 않는다
    private CategoryType typeByColumn(String value) {
        boolean income = contains(answer.incomeValues(), value);
        boolean expense = contains(answer.expenseValues(), value);
        if (value.isEmpty() || income == expense) {
            return null;
        }
        return income ? CategoryType.INCOME : CategoryType.EXPENSE;
    }

    private static boolean contains(List<String> values, String value) {
        return values != null && values.stream().anyMatch(value::equals);
    }

    private CategoryType typeBySign(boolean negative) {
        if ("INCOME".equals(answer.negativeType())) {
            return negative ? CategoryType.INCOME : CategoryType.EXPENSE;
        }
        if ("EXPENSE".equals(answer.negativeType())) {
            return negative ? CategoryType.EXPENSE : CategoryType.INCOME;
        }
        return null;
    }

    private record Money(Long amount, CategoryType type) {
    }
}
