import java.io.ByteArrayOutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 리뷰용 확인 코드. 주소가 잘못된 하이퍼링크가 있는 시트를 읽을 때 POI가 그 값을 로그에 쓰는지 본다. 가상 데이터만
 * 쓰고 파일을 쓰지 않는다. log4j-to-slf4j와 logback을 classpath에 넣어 앱과 같은 로그 경로로 실행한다.
 */
public class PoiLogProbe {

    static final String R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    static final String NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    static final String MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.";
    static final String XML = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>";
    static final String RELS = XML
            + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">";

    public static void main(String[] args) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            put(zip, "[Content_Types].xml", XML
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"" + MIME + "sheet.main+xml\"/>"
                    + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"" + MIME + "worksheet+xml\"/>"
                    + "</Types>");
            put(zip, "_rels/.rels", RELS + "<Relationship Id=\"rId1\" Type=\"" + R
                    + "/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>");
            put(zip, "xl/workbook.xml", XML + "<workbook xmlns=\"" + NS + "\" xmlns:r=\"" + R
                    + "\"><sheets><sheet name=\"a\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
            put(zip, "xl/_rels/workbook.xml.rels", RELS + "<Relationship Id=\"rId1\" Type=\"" + R
                    + "/worksheet\" Target=\"worksheets/sheet1.xml\"/></Relationships>");
            put(zip, "xl/worksheets/sheet1.xml", XML + "<worksheet xmlns=\"" + NS + "\" xmlns:r=\"" + R
                    + "\"><sheetData><row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>a</t></is></c></row></sheetData>"
                    + "<hyperlinks><hyperlink ref=\"A1\" r:id=\"rId1\"/></hyperlinks></worksheet>");
            put(zip, "xl/worksheets/_rels/sheet1.xml.rels", RELS + "<Relationship Id=\"rId1\" Type=\"" + R
                    + "/hyperlink\" Target=\"" + args[0] + "\" TargetMode=\"External\"/></Relationships>");
        }
        Method read = Class.forName("com.cashnest.upload.file.XlsxRowReader").getDeclaredMethod("read", byte[].class);
        read.setAccessible(true);
        try {
            System.out.println("result=OK rows=" + ((List<?>) read.invoke(null, (Object) bytes.toByteArray())).size());
        } catch (InvocationTargetException e) {
            System.out.println("result=" + e.getCause().getClass().getName());
        }
    }

    static void put(ZipOutputStream zip, String name, String text) throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(text.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
