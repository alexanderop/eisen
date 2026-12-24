// Compare two existing journey shots locally. Never update a baseline on a mismatch.
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

class CompareScreens {
    static BufferedImage read(String path) throws IOException {
        var image = ImageIO.read(Path.of(path).toFile());
        if (image == null) throw new IOException("Cannot decode " + path);
        return image;
    }

    public static void main(String[] args) throws IOException {
        var before = read(args[0]);
        var after = read(args[1]);
        int width = before.getWidth(), height = before.getHeight();
        if (width != after.getWidth() || height != after.getHeight()) {
            System.err.printf("Different sizes: %dx%d vs %dx%d%n", width, height, after.getWidth(), after.getHeight());
            System.exit(1);
        }
        var diff = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        long changed = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int pixel = after.getRGB(x, y);
                if (before.getRGB(x, y) != pixel) {
                    changed++;
                    diff.setRGB(x, y, 0xffff0066);
                } else {
                    diff.setRGB(x, y, (pixel & 0x00ffffff) | 0x40000000);
                }
            }
        }
        System.out.printf("%d of %d pixels changed%n", changed, (long) width * height);
        if (changed > 0) {
            var output = Files.createTempFile(Files.createDirectories(Path.of("verify")), "diff-", ".png");
            ImageIO.write(diff, "png", output.toFile());
            System.out.println("Review " + output.toAbsolutePath());
            System.exit(1);
        }
    }
}
