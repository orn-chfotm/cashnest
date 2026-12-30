import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/**
 * 리뷰용 측정 코드. 같은 PNG를 여러 스레드에서 동시에 줄인다. 파일을 쓰지 않는다. 인자: 가로 세로 동시 수.
 * JDK의 PNG 리더가 OutOfMemoryError를 IIOException으로 감싸므로 원인 예외까지 출력한다.
 */
public class PhotoPairProbe {

    public static void main(String[] args) throws Exception {
        byte[] file = png(Integer.parseInt(args[0]), Integer.parseInt(args[1]));
        Method shrink = Class.forName("com.cashnest.upload.file.ReceiptImageReader")
                .getDeclaredMethod("shrink", byte[].class);
        shrink.setAccessible(true);
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < Integer.parseInt(args[2]); i++) {
            Thread thread = new Thread(() -> {
                String outcome;
                try {
                    outcome = "OK bytes=" + ((byte[]) shrink.invoke(null, (Object) file)).length;
                } catch (InvocationTargetException e) {
                    StringBuilder chain = new StringBuilder();
                    for (Throwable t = e.getCause(); t != null; t = t.getCause()) {
                        StackTraceElement at = t.getStackTrace().length == 0 ? null : t.getStackTrace()[0];
                        chain.append(t.getClass().getName()).append('(').append(t.getMessage()).append(") at ")
                                .append(at).append(" <- ");
                    }
                    outcome = chain.toString();
                } catch (IllegalAccessException e) {
                    outcome = "probe error";
                }
                System.out.println(args[0] + "x" + args[1] + " fileKB=" + file.length / 1024 + " result=" + outcome);
            });
            threads.add(thread);
            thread.start();
        }
        for (Thread thread : threads) {
            thread.join();
        }
    }

    // 8비트 RGB, 모두 검은색
    static byte[] png(int width, int height) throws Exception {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        try (DeflaterOutputStream deflater = new DeflaterOutputStream(data, new Deflater(9))) {
            byte[] zeros = new byte[65536];
            for (long left = (width * 3L + 1) * height; left > 0; left -= zeros.length) {
                deflater.write(zeros, 0, (int) Math.min(left, zeros.length));
            }
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeLong(0x89504E470D0A1A0AL);
        chunk(out, "IHDR", ByteBuffer.allocate(13).putInt(width).putInt(height).put((byte) 8).put((byte) 2)
                .put((byte) 0).put((byte) 0).put((byte) 0).array());
        chunk(out, "IDAT", data.toByteArray());
        chunk(out, "IEND", new byte[0]);
        return bytes.toByteArray();
    }

    static void chunk(DataOutputStream out, String type, byte[] body) throws Exception {
        byte[] name = type.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(name);
        crc.update(body);
        out.writeInt(body.length);
        out.write(name);
        out.write(body);
        out.writeInt((int) crc.getValue());
    }
}
