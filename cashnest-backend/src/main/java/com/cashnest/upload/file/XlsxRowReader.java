package com.cashnest.upload.file;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Iterator;
import java.util.List;
import javax.xml.parsers.ParserConfigurationException;
import org.apache.poi.openxml4j.exceptions.OpenXML4JException;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.util.XMLHelper;
import org.apache.poi.xssf.eventusermodel.ReadOnlySharedStringsTable;
import org.apache.poi.xssf.eventusermodel.XSSFReader;
import org.apache.poi.xssf.usermodel.XSSFRelation;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.DefaultHandler;

/**
 * xlsx의 첫 시트를 SAX로 한 행씩 읽는다. 수식은 계산하지 않고 저장된 값만 읽는다.
 */
final class XlsxRowReader {

    private static final int MAX_COLUMNS = 16_384;

    // 압축을 푼 항목 하나의 상한. JVM 전역 설정이라 여기에서만 넣는다
    static {
        ZipSecureFile.setMaxEntrySize(50L * 1024 * 1024);
    }

    private XlsxRowReader() {
    }

    static List<SheetRow> read(byte[] content)
            throws IOException, OpenXML4JException, SAXException, ParserConfigurationException {
        SheetRows rows = new SheetRows();
        OPCPackage workbook = OPCPackage.open(new ByteArrayInputStream(content));
        try {
            XSSFReader reader = new XSSFReader(workbook);
            Iterator<InputStream> sheets = reader.getSheetsData();
            if (sheets.hasNext()) {
                SheetHandler handler = new SheetHandler(rows, new ReadOnlySharedStringsTable(workbook, false),
                        dateStyles(workbook), isDate1904(reader));
                try (InputStream sheet = sheets.next()) {
                    parse(sheet, handler);
                }
            }
        } finally {
            // 읽기만 하므로 저장하지 않고 닫는다
            workbook.revert();
        }
        return rows.toList();
    }

    // 스타일 파일이 없으면 null이다
    private static BitSet dateStyles(OPCPackage workbook)
            throws IOException, OpenXML4JException, SAXException, ParserConfigurationException {
        List<PackagePart> parts = workbook.getPartsByContentType(XSSFRelation.STYLES.getContentType());
        if (parts.isEmpty()) {
            return null;
        }
        try (InputStream styles = parts.get(0).getInputStream()) {
            return XlsxDateStyles.read(styles);
        }
    }

    private static boolean isDate1904(XSSFReader reader)
            throws IOException, OpenXML4JException, SAXException, ParserConfigurationException {
        boolean[] date1904 = new boolean[1];
        try (InputStream workbookXml = reader.getWorkbookData()) {
            parse(workbookXml, new DefaultHandler() {
                @Override
                public void startElement(String uri, String localName, String qName, Attributes attributes) {
                    if ("workbookPr".equals(localName)) {
                        String value = attributes.getValue("date1904");
                        date1904[0] = "1".equals(value) || "true".equals(value);
                    }
                }
            });
        }
        return date1904[0];
    }

    // POI의 XMLReader는 DOCTYPE을 거절해 외부 참조를 읽지 않는다
    static void parse(InputStream xml, DefaultHandler handler)
            throws IOException, SAXException, ParserConfigurationException {
        XMLReader xmlReader = XMLHelper.newXMLReader();
        xmlReader.setContentHandler(handler);
        xmlReader.parse(new InputSource(xml));
    }

    private static final class SheetHandler extends DefaultHandler {

        private final SheetRows rows;
        private final ReadOnlySharedStringsTable sharedStrings;
        private final BitSet dateStyles;
        private final boolean date1904;

        private final List<String> cells = new ArrayList<>();
        private final StringBuilder value = new StringBuilder();
        private int rowNumber;
        private int column;
        private String type;
        private String style;
        private boolean formula;
        private boolean hasValue;
        private boolean unsavedFormula;
        private boolean collecting;
        private boolean phonetic;

        private SheetHandler(SheetRows rows, ReadOnlySharedStringsTable sharedStrings, BitSet dateStyles,
                boolean date1904) {
            this.rows = rows;
            this.sharedStrings = sharedStrings;
            this.dateStyles = dateStyles;
            this.date1904 = date1904;
        }

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attributes) {
            switch (localName) {
                case "row" -> startRow(attributes.getValue("r"));
                case "c" -> startCell(attributes);
                case "f" -> formula = true;
                case "rPh" -> phonetic = true;
                // v는 저장된 값, t는 inlineStr의 글자다(후리가나 제외)
                case "v", "t" -> {
                    collecting = !phonetic;
                    hasValue = true;
                }
                default -> {
                }
            }
        }

        @Override
        public void characters(char[] ch, int start, int length) {
            if (collecting) {
                value.append(ch, start, length);
            }
        }

        @Override
        public void endElement(String uri, String localName, String qName) {
            switch (localName) {
                case "v", "t" -> collecting = false;
                case "rPh" -> phonetic = false;
                case "c" -> endCell();
                // 저장된 값이 없는 수식이 있으면 값이 모두 비어도 행으로 남겨 오류 행이 되게 한다
                case "row" -> rows.add(rowNumber, cells, unsavedFormula);
                default -> {
                }
            }
        }

        private void startRow(String reference) {
            int next = reference == null ? rowNumber + 1 : Integer.parseInt(reference);
            if (next <= rowNumber) {
                throw new IllegalStateException("row order");
            }
            rowNumber = next;
            column = -1;
            cells.clear();
            unsavedFormula = false;
        }

        private void startCell(Attributes attributes) {
            String reference = attributes.getValue("r");
            column = reference == null ? column + 1 : columnOf(reference);
            type = attributes.getValue("t");
            style = attributes.getValue("s");
            value.setLength(0);
            formula = false;
            hasValue = false;
        }

        private void endCell() {
            unsavedFormula |= formula && !hasValue;
            String text = cellText();
            if (text.isBlank()) {
                return;
            }
            if (column >= MAX_COLUMNS) {
                throw new IllegalStateException("column limit");
            }
            while (cells.size() <= column) {
                cells.add("");
            }
            cells.set(column, text);
        }

        private String cellText() {
            String raw = value.toString();
            if (raw.isEmpty()) {
                return "";
            }
            if ("s".equals(type)) {
                return sharedStrings.getItemAt(Integer.parseInt(raw)).getString();
            }
            if ("b".equals(type)) {
                return "1".equals(raw) ? "TRUE" : "FALSE";
            }
            if (type != null && !"n".equals(type)) {
                return raw;
            }
            double number = Double.parseDouble(raw);
            if (isDateStyle() && DateUtil.isValidExcelDate(number)) {
                return DateUtil.getLocalDateTime(number, date1904).toLocalDate().toString();
            }
            return BigDecimal.valueOf(number).stripTrailingZeros().toPlainString();
        }

        private boolean isDateStyle() {
            if (dateStyles == null) {
                return false;
            }
            int index = style == null ? 0 : Integer.parseInt(style);
            return index >= 0 && dateStyles.get(index);
        }

        // "AB12" 형식의 셀 주소에서 0부터 세는 열 번호를 구한다
        private static int columnOf(String reference) {
            int column = 0;
            for (int i = 0; i < reference.length() && Character.isLetter(reference.charAt(i)); i++) {
                column = column * 26 + Character.toUpperCase(reference.charAt(i)) - 'A' + 1;
                if (column > MAX_COLUMNS) {
                    throw new IllegalStateException("column limit");
                }
            }
            if (column == 0) {
                throw new IllegalStateException("cell reference");
            }
            return column - 1;
        }
    }
}
