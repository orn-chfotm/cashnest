package com.cashnest.upload.file;

import com.cashnest.global.error.code.SystemExceptionCode;
import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.upload.code.UploadExceptionCode;
import com.cashnest.upload.domain.UploadSourceType;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Callable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** 파일의 형식·크기·내용을 확인하고 읽는다. 원본 바이트는 돌려주는 값에 남기지 않는다. */
@Component
public class UploadFileReader {

    private static final Logger log = LoggerFactory.getLogger(UploadFileReader.class);

    private static final int MAX_PHOTO_BYTES = 10 * 1024 * 1024;
    private static final int MAX_SHEET_BYTES = 5 * 1024 * 1024;
    private static final int MAX_TEXT_LINES = 40;
    private static final int MAX_TEXT_CHARS = 4000;

    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] ZIP_SIGNATURE = {'P', 'K'};
    // 암호를 건 xlsx와 옛 xls의 형식. 지원하지 않는 형식이 아니라 읽을 수 없는 파일로 알린다
    private static final byte[] OLE2_SIGNATURE = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0};

    private static final Charset CP949 = Charset.forName("x-windows-949");

    private final XlsxReadGate xlsxReadGate;

    @Autowired
    public UploadFileReader(XlsxReadGate xlsxReadGate) {
        this.xlsxReadGate = xlsxReadGate;
    }

    /** 다른 읽기와 자리를 나누지 않는 읽기. */
    public UploadFileReader() {
        this(new XlsxReadGate());
    }

    /**
     * 파일 이름의 확장자로 종류를 고르고, 크기와 내용을 확인해 읽는다.
     *
     * @param fileName 올린 파일의 이름. null이면 지원하지 않는 파일로 본다
     * @throws ApplicationException {@code FILE_TOO_LARGE}: 사진 10MB, 엑셀·CSV 5MB를 넘을 때,
     *         {@code UPLOAD_FILE_TYPE_UNSUPPORTED}: 확장자가 대상이 아니거나 내용이 그 형식이 아닐 때,
     *         {@code UPLOAD_FILE_UNREADABLE}: 깨졌거나 암호가 걸려 읽을 수 없을 때,
     *         {@code UPLOAD_IMAGE_RESOLUTION_EXCEEDED}: 사진이 1억 화소를 넘을 때,
     *         {@code UPLOAD_ROW_LIMIT_EXCEEDED}: 머리글을 뺀 행이 1,000을 넘을 때,
     *         {@code UPLOAD_TEXT_LIMIT_EXCEEDED}: 텍스트가 40줄이나 4,000자를 넘을 때,
     *         {@code UPLOAD_NO_ROWS}: 읽을 내용이 없을 때,
     *         {@code UPLOAD_QUEUE_FULL}: 엑셀을 읽을 차례가 10초 안에 오지 않을 때
     */
    public UploadContent read(String fileName, byte[] content) {
        if (fileName == null || fileName.lastIndexOf('.') < 0) {
            throw unsupported();
        }
        return switch (fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)) {
            case "jpg", "jpeg" -> readPhoto(content, JPEG_SIGNATURE);
            case "png" -> readPhoto(content, PNG_SIGNATURE);
            case "xlsx" -> readXlsx(content);
            case "csv" -> readCsv(content);
            case "txt" -> readText(content);
            default -> throw unsupported();
        };
    }

    private UploadContent readPhoto(byte[] content, byte[] signature) {
        requireSize(content, MAX_PHOTO_BYTES);
        requireNotEmpty(content);
        if (!startsWith(content, signature)) {
            throw unsupported();
        }
        return new ReceiptContent(parse(UploadSourceType.RECEIPT, () -> ReceiptImageReader.shrink(content)));
    }

    private UploadContent readXlsx(byte[] content) {
        requireSize(content, MAX_SHEET_BYTES);
        requireNotEmpty(content);
        if (!startsWith(content, ZIP_SIGNATURE) && !startsWith(content, OLE2_SIGNATURE)) {
            throw unsupported();
        }
        // 템플릿인지는 머리글을 읽어야 알 수 있어 로그에는 SPREADSHEET로 적는다
        return toSheetContent(parse(UploadSourceType.SPREADSHEET,
                () -> xlsxReadGate.run(() -> XlsxRowReader.read(content))));
    }

    private UploadContent readCsv(byte[] content) {
        requireSize(content, MAX_SHEET_BYTES);
        requireNotEmpty(content);
        requireNoNul(content);
        return toSheetContent(parse(UploadSourceType.SPREADSHEET, () -> CsvRowReader.read(decode(content))));
    }

    private UploadContent toSheetContent(List<SheetRow> rows) {
        // 머리글만 있는 파일도 내용이 없는 것이다
        if (rows.size() <= 1) {
            throw new ApplicationException(UploadExceptionCode.UPLOAD_NO_ROWS);
        }
        if (TemplateRowMapper.isTemplateHeader(rows.getFirst())) {
            return new TemplateContent(rows.stream().skip(1).map(TemplateRowMapper::map).toList());
        }
        return new SpreadsheetContent(rows);
    }

    // 텍스트는 파일 크기 제한 없이 줄 수와 글자 수로 막는다
    private UploadContent readText(byte[] content) {
        requireNotEmpty(content);
        requireNoNul(content);
        String text = parse(UploadSourceType.TEXT, () -> decode(content));
        List<TextLine> lines = new ArrayList<>();
        int characters = 0;
        int lineNumber = 0;
        for (String line : (Iterable<String>) text.lines()::iterator) {
            lineNumber++;
            if (line.isBlank()) {
                continue;
            }
            characters += line.length();
            if (lines.size() == MAX_TEXT_LINES || characters > MAX_TEXT_CHARS) {
                throw new ApplicationException(UploadExceptionCode.UPLOAD_TEXT_LIMIT_EXCEEDED);
            }
            lines.add(new TextLine(lineNumber, line));
        }
        if (lines.isEmpty()) {
            throw new ApplicationException(UploadExceptionCode.UPLOAD_NO_ROWS);
        }
        return new TextContent(lines);
    }

    // 예외 메시지에 파일 내용이 섞일 수 있어 클래스 이름만 남기고 cause를 넘기지 않는다
    private <T> T parse(UploadSourceType sourceType, Callable<T> parser) {
        try {
            return parser.call();
        } catch (ApplicationException e) {
            throw e;
        } catch (Exception e) {
            log.warn("upload file unreadable sourceType={} exception={}", sourceType, e.getClass().getSimpleName());
            throw new ApplicationException(UploadExceptionCode.UPLOAD_FILE_UNREADABLE);
        }
    }

    // UTF-8로 엄격하게 풀어 보고 실패하면 CP949로 푼다. BOM은 지운다
    private static String decode(byte[] content) throws CharacterCodingException {
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content)).toString();
        } catch (CharacterCodingException e) {
            text = CP949.newDecoder().decode(ByteBuffer.wrap(content)).toString();
        }
        return text.startsWith("\uFEFF") ? text.substring(1) : text;
    }

    private static void requireSize(byte[] content, int maxBytes) {
        if (content.length > maxBytes) {
            throw new ApplicationException(SystemExceptionCode.FILE_TOO_LARGE);
        }
    }

    private static void requireNotEmpty(byte[] content) {
        if (content.length == 0) {
            throw new ApplicationException(UploadExceptionCode.UPLOAD_NO_ROWS);
        }
    }

    private static void requireNoNul(byte[] content) {
        for (byte b : content) {
            if (b == 0) {
                throw unsupported();
            }
        }
    }

    private static boolean startsWith(byte[] content, byte[] signature) {
        return content.length >= signature.length
                && Arrays.equals(content, 0, signature.length, signature, 0, signature.length);
    }

    private static ApplicationException unsupported() {
        return new ApplicationException(UploadExceptionCode.UPLOAD_FILE_TYPE_UNSUPPORTED);
    }
}
