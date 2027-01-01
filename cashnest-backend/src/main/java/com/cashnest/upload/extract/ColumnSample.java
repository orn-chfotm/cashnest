package com.cashnest.upload.extract;

import com.cashnest.upload.file.SheetRow;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 열 뜻을 물을 때 보내는 앞쪽 행. 숫자와 사람 이름을 가린다. */
final class ColumnSample {

    private static final int MAX_CELL_LENGTH = 100;
    private static final String HIDDEN = "*";

    // 사람 이름이 옆에 오는 말. '가맹점 이름'처럼 사람이 아닌 것의 이름은 뺀다
    private static final String NAME_WORDS = "성\\s*명|성\\s*함|고\\s*객\\s*명|회\\s*원\\s*명|사용자\\s*명|이용자\\s*명"
            + "|예\\s*금\\s*주|소\\s*유\\s*[자주]|명\\s*의\\s*[자인]"
            + "|(?<!(?:가맹점|상점|상호|가게|매장|업체|상품|품목|파일|카드|은행|계좌)\\s?)이\\s*름";
    private static final Pattern NAME_WORD = Pattern.compile(NAME_WORDS);
    // 이름을 뜻하는 말 뒤에 이것만 있으면 값 없이 제목만 있는 칸이다
    private static final Pattern LABEL_TAIL = Pattern.compile(
            "(?:" + NAME_WORDS + "|명|국문|영문|한글|대표|본인|[\\s:：/_()\\[\\]-])*");
    private static final Pattern ANY_DIGIT = Pattern.compile(".*[0-9０-９].*", Pattern.DOTALL);

    /** AI에 보내는 행 하나. {@code cells}는 {@code "A=값"} 형식이며 빈 칸은 뺀다. */
    record Row(int row, List<String> cells) {
    }

    private ColumnSample() {
    }

    static List<Row> of(List<SheetRow> rows) {
        List<List<String>> values = rows.stream()
                .map(row -> (List<String>) new ArrayList<>(row.cells().stream().map(String::strip).toList()))
                .toList();
        hideNames(values);

        List<Row> sample = new ArrayList<>();
        for (int r = 0; r < rows.size(); r++) {
            List<String> cells = new ArrayList<>();
            for (int c = 0; c < values.get(r).size(); c++) {
                String value = values.get(r).get(c);
                if (!value.isEmpty()) {
                    cells.add(letters(c) + "=" + AiText.cut(AiText.maskDigits(value), MAX_CELL_LENGTH));
                }
            }
            sample.add(new Row(rows.get(r).rowNumber(), cells));
        }
        return sample;
    }

    /**
     * 값 없이 이름을 나타내는 제목만 있는 칸인지 본다.
     *
     * @param value 앞뒤 공백을 뺀 칸 값
     */
    static boolean isNameTitle(String value) {
        Matcher word = NAME_WORD.matcher(value);
        return word.find() && LABEL_TAIL.matcher(value.substring(word.end())).matches();
    }

    /**
     * 이름을 뜻하는 말이 있는 칸의 뒤쪽 글자와 오른쪽 칸을 가린다. 값 없이 제목만 있는 칸이면 아래 칸들도 가린다.
     */
    private static void hideNames(List<List<String>> values) {
        // 먼저 가린 칸에 있던 말도 놓치지 않게 가리기 전의 값으로 판정한다
        List<List<String>> original = values.stream().map(List::copyOf).toList();
        for (int r = 0; r < values.size(); r++) {
            List<String> row = values.get(r);
            for (int c = 0; c < row.size(); c++) {
                String value = original.get(r).get(c);
                Matcher word = NAME_WORD.matcher(value);
                if (!word.find()) {
                    continue;
                }
                boolean label = isNameTitle(value);
                // 이미 통째로 가린 칸은 앞부분을 되살리지 않는다
                if (!label && !HIDDEN.equals(row.get(c))) {
                    row.set(c, value.substring(0, word.end()) + HIDDEN);
                }
                hideRight(row, c);
                // 칸이 둘뿐인 행은 '제목: 값' 모양이라 아래 칸은 다른 내용이다
                if (label && original.get(r).stream().filter(cell -> !cell.isEmpty()).count() != 2) {
                    hideBelow(values, r, c);
                }
            }
        }
    }

    private static void hideRight(List<String> row, int column) {
        for (int c = column + 1; c < row.size(); c++) {
            if (!row.get(c).isEmpty()) {
                row.set(c, HIDDEN);
                return;
            }
        }
    }

    // 숫자가 있는 칸은 이름이 아니다. 날짜·금액 열을 알아볼 수 있게 남긴다
    private static void hideBelow(List<List<String>> values, int row, int column) {
        for (int r = row + 1; r < values.size(); r++) {
            List<String> below = values.get(r);
            if (column < below.size() && !below.get(column).isEmpty()
                    && !ANY_DIGIT.matcher(below.get(column)).matches()) {
                below.set(column, HIDDEN);
            }
        }
    }

    // 0부터의 위치를 A, B, ..., Z, AA 같은 열 문자로 바꾼다
    static String letters(int index) {
        StringBuilder letters = new StringBuilder();
        for (int n = index + 1; n > 0; n = (n - 1) / 26) {
            letters.append((char) ('A' + (n - 1) % 26));
        }
        return letters.reverse().toString();
    }
}
