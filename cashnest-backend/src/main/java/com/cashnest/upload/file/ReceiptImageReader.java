package com.cashnest.upload.file;

import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.upload.code.UploadExceptionCode;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/**
 * 영수증 사진을 약 110만 화소의 JPEG로 다시 저장한다. 위치 정보 같은 메타데이터는 남지 않는다.
 * 디스크 캐시를 쓰지 않도록 메모리 스트림만 쓴다.
 */
final class ReceiptImageReader {

    private static final long MAX_SOURCE_PIXELS = 100_000_000L;
    // 세로로 긴 영수증의 글자를 지키려고 긴 변이 아니라 전체 화소를 기준으로 줄인다
    private static final double TARGET_PIXELS = 1_100_000;
    // JPEG은 한 변이 65,500화소를 넘으면 저장할 수 없다
    private static final int MAX_JPEG_SIDE = 65_500;

    private static final int ORIENTATION_TAG = 0x0112;

    private ReceiptImageReader() {
    }

    static byte[] shrink(byte[] content) throws IOException {
        try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(content))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw new IOException("no image reader");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                // 화소를 읽기 전에 확인한다
                if ((long) width * height > MAX_SOURCE_PIXELS) {
                    throw new ApplicationException(UploadExceptionCode.UPLOAD_IMAGE_RESOLUTION_EXCEEDED);
                }
                double scale = Math.min(1, Math.sqrt(TARGET_PIXELS / ((double) width * height)));
                int targetWidth = Math.max(1, (int) Math.round(width * scale));
                int targetHeight = Math.max(1, (int) Math.round(height * scale));
                if (targetWidth > MAX_JPEG_SIDE || targetHeight > MAX_JPEG_SIDE) {
                    throw new ApplicationException(UploadExceptionCode.UPLOAD_IMAGE_RESOLUTION_EXCEEDED);
                }
                // 목표의 두 배 크기까지는 건너뛰며 읽고, 남은 축소는 보간해 글자가 덜 깨지게 한다
                int step = Math.max(1, (int) (1 / (scale * 2)));
                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceSubsampling(step, step, 0, 0);
                BufferedImage scaled = resize(reader.read(0, param), targetWidth, targetHeight);
                return writeJpeg(rotate(scaled, orientation(content)));
            } finally {
                reader.dispose();
            }
        }
    }

    // 투명한 부분은 흰색이 된다
    private static BufferedImage resize(BufferedImage source, int width, int height) {
        BufferedImage target = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = target.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, width, height);
        graphics.drawImage(source, 0, 0, width, height, null);
        graphics.dispose();
        return target;
    }

    // EXIF 회전값(1~8)대로 바로 세운다
    private static BufferedImage rotate(BufferedImage image, int orientation) {
        int w = image.getWidth();
        int h = image.getHeight();
        AffineTransform transform = switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, w);
            default -> null;
        };
        if (transform == null) {
            return image;
        }
        boolean swaps = orientation >= 5;
        BufferedImage target = new BufferedImage(swaps ? h : w, swaps ? w : h, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = target.createGraphics();
        graphics.drawImage(image, transform, null);
        graphics.dispose();
        return target;
    }

    // JPEG 앞부분의 APP1(Exif)에서 회전값을 읽는다. 없거나 형식이 틀리면 1(그대로)
    private static int orientation(byte[] content) {
        ByteBuffer jpeg = ByteBuffer.wrap(content);
        try {
            if ((jpeg.getShort(0) & 0xFFFF) != 0xFFD8) {
                return 1;
            }
            int position = 2;
            while ((jpeg.get(position) & 0xFF) == 0xFF) {
                int marker = jpeg.get(position + 1) & 0xFF;
                if (marker == 0xDA || marker == 0xD9) {
                    break;
                }
                int length = jpeg.getShort(position + 2) & 0xFFFF;
                // "Exif"와 NUL 2바이트 뒤에 TIFF 구조가 온다
                if (marker == 0xE1 && jpeg.getInt(position + 4) == 0x45786966) {
                    return tiffOrientation(jpeg.slice(position + 10, length - 8));
                }
                position += 2 + length;
            }
            return 1;
        } catch (IndexOutOfBoundsException e) {
            return 1;
        }
    }

    private static int tiffOrientation(ByteBuffer tiff) {
        tiff.order(tiff.get(0) == 'I' ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        int directory = tiff.getInt(4);
        int entries = tiff.getShort(directory) & 0xFFFF;
        for (int i = 0; i < entries; i++) {
            int entry = directory + 2 + i * 12;
            if ((tiff.getShort(entry) & 0xFFFF) == ORIENTATION_TAG) {
                return tiff.getShort(entry + 8);
            }
        }
        return 1;
    }

    private static byte[] writeJpeg(BufferedImage image) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ImageOutputStream out = new MemoryCacheImageOutputStream(bytes)) {
            writer.setOutput(out);
            writer.write(new IIOImage(image, null, null));
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }
}
