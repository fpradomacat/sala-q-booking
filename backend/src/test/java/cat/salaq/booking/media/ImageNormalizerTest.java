package cat.salaq.booking.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ImageNormalizerTest {

    private static byte[] picture(int width, int height, int type, String format) throws IOException {
        var image = new BufferedImage(width, height, type);
        var g = image.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, width, height);
        g.dispose();
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    private static BufferedImage read(byte[] bytes) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(bytes));
    }

    @Test
    void aBigPictureBecomesASmallSquareJpeg() throws IOException {
        var photo = ImageNormalizer.avatar(picture(1600, 900, BufferedImage.TYPE_INT_RGB, "jpg"));

        assertThat(photo.contentType()).isEqualTo("image/jpeg");
        var result = read(photo.bytes());
        assertThat(result.getWidth()).isEqualTo(ImageNormalizer.AVATAR_SIDE).isEqualTo(result.getHeight());
        assertThat(photo.bytes().length).isLessThan(100_000);
    }

    @Test
    void aSmallPictureIsCroppedButNeverEnlarged() throws IOException {
        var result = read(ImageNormalizer.avatar(picture(200, 120, BufferedImage.TYPE_INT_RGB, "png")).bytes());

        assertThat(result.getWidth()).isEqualTo(120).isEqualTo(result.getHeight());
    }

    @Test
    void transparencyBecomesWhiteNotBlack() throws IOException {
        var image = new BufferedImage(50, 50, BufferedImage.TYPE_INT_ARGB); // fully transparent
        var out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);

        var result = read(ImageNormalizer.avatar(out.toByteArray()).bytes());

        assertThat(new Color(result.getRGB(25, 25)).getRed()).isGreaterThan(240);
    }

    @Test
    void whatIsNotAJpegOrPngIsRefusedWhateverItIsCalled() {
        assertThatThrownBy(() -> ImageNormalizer.avatar("<svg onload=alert(1)/>".getBytes()))
                .isInstanceOf(InvalidImageException.class);
        assertThatThrownBy(() -> ImageNormalizer.avatar("GIF89a".getBytes())).isInstanceOf(InvalidImageException.class);
        assertThatThrownBy(() -> ImageNormalizer.avatar(new byte[0])).isInstanceOf(InvalidImageException.class);
        assertThatThrownBy(() -> ImageNormalizer.avatar(null)).isInstanceOf(InvalidImageException.class);
    }

    @Test
    void aBrokenPictureWithTheRightFirstBytesIsRefused() {
        var broken = new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3, 4, 5, 6, 7, 8, 9};

        assertThatThrownBy(() -> ImageNormalizer.avatar(broken)).isInstanceOf(InvalidImageException.class);
    }

    @Test
    void aFileOverTheLimitIsRefusedBeforeAnythingElse() {
        var big = new byte[ImageNormalizer.MAX_BYTES + 1];
        big[0] = (byte) 0xFF;
        big[1] = (byte) 0xD8;
        big[2] = (byte) 0xFF;

        assertThatThrownBy(() -> ImageNormalizer.avatar(big))
                .isInstanceOf(InvalidImageException.class)
                .hasMessageContaining("too big");
    }

    @Test
    void aSmallFileThatClaimsToBeHugeIsRefusedWithoutDecodingIt() throws IOException {
        // 7000 x 7000 of one colour compresses to a few KB but would need ~150 MB once decoded.
        var bomb = picture(7000, 7000, BufferedImage.TYPE_BYTE_GRAY, "png");

        assertThat(bomb.length).isLessThan(ImageNormalizer.MAX_BYTES);
        assertThatThrownBy(() -> ImageNormalizer.avatar(bomb))
                .isInstanceOf(InvalidImageException.class)
                .hasMessageContaining("pixels");
    }

    @Test
    void aBannerIsCroppedToThreeByTwoAndShrunk() throws IOException {
        var square = read(ImageNormalizer.banner(picture(2000, 2000, BufferedImage.TYPE_INT_RGB, "jpg")).bytes());
        var wide = read(ImageNormalizer.banner(picture(3000, 1000, BufferedImage.TYPE_INT_RGB, "png")).bytes());

        assertThat(square.getWidth()).isEqualTo(ImageNormalizer.BANNER_WIDTH);
        assertThat(square.getHeight()).isEqualTo(600);
        assertThat(wide.getWidth() * 2).isEqualTo(wide.getHeight() * 3);
        assertThat(wide.getWidth()).isLessThanOrEqualTo(ImageNormalizer.BANNER_WIDTH);
    }
}
