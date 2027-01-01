package cat.salaq.booking.identity.application;

import cat.salaq.booking.identity.domain.RuleViolationException;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.MemoryCacheImageInputStream;

/**
 * Turns whatever was uploaded into a small square JPEG. Only JPEG and PNG are accepted, recognised
 * by their first bytes and not by the name or the declared type; the size is checked before the
 * picture is decoded, so a tiny file that expands into a huge image is refused. Decoding and
 * re-encoding drops everything that is not pixels (EXIF, locations, embedded data).
 */
public final class ImageNormalizer {

    /** The largest file accepted. */
    public static final int MAX_BYTES = 5 * 1024 * 1024;

    static final int MAX_SIDE = 6000;
    static final long MAX_PIXELS = 24_000_000L;
    static final int AVATAR_SIDE = 480;
    private static final float JPEG_QUALITY = 0.85f;

    private ImageNormalizer() {}

    /** A picture ready to store and serve. */
    public record Photo(byte[] bytes, String contentType) {}

    /** The picture cropped to a square around its centre, at most {@value #AVATAR_SIDE} pixels a side. */
    public static Photo avatar(byte[] raw) {
        if (raw == null || raw.length == 0) {
            throw new RuleViolationException("No picture was sent");
        }
        if (raw.length > MAX_BYTES) {
            throw new RuleViolationException("The picture is too big (5 MB at most)");
        }
        if (!isJpeg(raw) && !isPng(raw)) {
            throw new RuleViolationException("Only JPEG or PNG pictures are accepted");
        }
        try {
            var source = decode(raw);
            int side = Math.min(source.getWidth(), source.getHeight());
            var square = source.getSubimage((source.getWidth() - side) / 2, (source.getHeight() - side) / 2, side, side);
            int target = Math.min(side, AVATAR_SIDE);
            var out = new BufferedImage(target, target, BufferedImage.TYPE_INT_RGB);
            var g = out.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g.setColor(Color.WHITE); // transparent PNGs become white, not black
                g.fillRect(0, 0, target, target);
                g.drawImage(square, 0, 0, target, target, null);
            } finally {
                g.dispose();
            }
            return new Photo(encodeJpeg(out), "image/jpeg");
        } catch (IOException | RuntimeException unreadable) {
            if (unreadable instanceof RuleViolationException rule) {
                throw rule;
            }
            throw new RuleViolationException("The picture could not be read");
        }
    }

    private static BufferedImage decode(byte[] raw) throws IOException {
        try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(raw))) {
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) {
                throw new RuleViolationException("The picture could not be read");
            }
            var reader = readers.next();
            try {
                reader.setInput(stream, true, true);
                long width = reader.getWidth(0);
                long height = reader.getHeight(0);
                if (width > MAX_SIDE || height > MAX_SIDE || width * height > MAX_PIXELS) {
                    throw new RuleViolationException("The picture has too many pixels");
                }
                var image = reader.read(0);
                if (image == null) {
                    throw new RuleViolationException("The picture could not be read");
                }
                return image;
            } finally {
                reader.dispose();
            }
        }
    }

    private static byte[] encodeJpeg(BufferedImage image) throws IOException {
        var writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        var bytes = new ByteArrayOutputStream();
        try (var out = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(out);
            var params = writer.getDefaultWriteParam();
            params.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            params.setCompressionQuality(JPEG_QUALITY);
            writer.write(null, new IIOImage(image, null, null), params);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }

    private static boolean isJpeg(byte[] b) {
        return b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
    }

    private static boolean isPng(byte[] b) {
        return b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
    }
}
