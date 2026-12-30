package com.cashnest.upload.file;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.BitSet;
import javax.xml.parsers.ParserConfigurationException;
import org.apache.poi.ss.usermodel.BuiltinFormats;
import org.apache.poi.ss.usermodel.DateUtil;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/**
 * 스타일 XML에서 스타일 번호별 날짜 여부만 읽는다.
 * POI의 스타일 객체는 항목이 많은 파일에서 메모리를 크게 써 만들지 않는다.
 */
final class XlsxDateStyles extends DefaultHandler {

    // 서식 번호는 POI처럼 short로 자르므로 가짓수가 65,536개를 넘지 않는다
    private static final int FORMAT_COUNT = 1 << 16;

    // xf 순서대로의 서식 번호. 숫자가 아닌 것은 unreadable에 표시한다
    private short[] xfFormats = new short[64];
    private final BitSet unreadable = new BitSet();
    private int xfCount;

    // 사용자 서식은 글자를 저장하지 않고 정의 여부와 날짜 여부만 저장한다
    private final BitSet customDefined = new BitSet(FORMAT_COUNT);
    private final BitSet customDate = new BitSet(FORMAT_COUNT);

    private int depth;
    // styleSheet 바로 아래의 현재 요소 이름
    private String section;

    private XlsxDateStyles() {
    }

    /** 날짜인 스타일 번호의 집합. cellXfs에 xf가 없으면 null이다. */
    static BitSet read(InputStream stylesXml) throws IOException, SAXException, ParserConfigurationException {
        XlsxDateStyles styles = new XlsxDateStyles();
        XlsxRowReader.parse(stylesXml, styles);
        return styles.xfCount == 0 ? null : styles.dateStyles();
    }

    @Override
    public void startElement(String uri, String localName, String qName, Attributes attributes) {
        depth++;
        if (depth == 2) {
            section = localName;
        } else if (depth == 3) {
            if ("cellXfs".equals(section) && "xf".equals(localName)) {
                addXf(attributes.getValue("numFmtId"));
            } else if ("numFmts".equals(section) && "numFmt".equals(localName)) {
                addNumberFormat(attributes.getValue("numFmtId"), attributes.getValue("formatCode"));
            }
        }
    }

    @Override
    public void endElement(String uri, String localName, String qName) {
        depth--;
    }

    private void addXf(String numFmtId) {
        Short format = numFmtId == null ? Short.valueOf((short) 0) : formatNumber(numFmtId);
        if (xfCount == xfFormats.length) {
            xfFormats = Arrays.copyOf(xfFormats, xfCount * 2);
        }
        if (format == null) {
            unreadable.set(xfCount);
        } else {
            xfFormats[xfCount] = format;
        }
        xfCount++;
    }

    // 같은 번호가 다시 나오면 마지막 것을 쓴다
    private void addNumberFormat(String numFmtId, String formatCode) {
        Short format = numFmtId == null ? null : formatNumber(numFmtId);
        if (format == null) {
            return;
        }
        int index = Short.toUnsignedInt(format);
        customDefined.set(index, formatCode != null);
        customDate.set(index, formatCode != null && isDateFormat(format, formatCode));
    }

    private static Short formatNumber(String value) {
        try {
            return (short) Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // numFmts가 cellXfs 뒤에 올 수 있어 다 읽은 뒤에 판정한다
    private BitSet dateStyles() {
        BitSet dates = new BitSet();
        BitSet judged = new BitSet(FORMAT_COUNT);
        BitSet builtinDate = new BitSet(FORMAT_COUNT);
        for (int i = 0; i < xfCount; i++) {
            if (unreadable.get(i)) {
                continue;
            }
            short format = xfFormats[i];
            int index = Short.toUnsignedInt(format);
            if (!customDefined.get(index) && !judged.get(index)) {
                judged.set(index);
                builtinDate.set(index, isDateFormat(format, BuiltinFormats.getBuiltinFormat(format)));
            }
            if (customDefined.get(index) ? customDate.get(index) : builtinDate.get(index)) {
                dates.set(i);
            }
        }
        return dates;
    }

    // 27~31, 34~36, 50~58은 한글 Excel의 내장 날짜 서식이다. POI는 날짜로 알지 못한다
    private static boolean isDateFormat(int format, String formatCode) {
        return (format >= 27 && format <= 31) || (format >= 34 && format <= 36) || (format >= 50 && format <= 58)
                || DateUtil.isADateFormat(format, formatCode);
    }
}
