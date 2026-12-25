package locker.features.card.domain;

import java.io.ByteArrayInputStream;
import java.util.Base64;

import javax.imageio.ImageIO;

/** Reject invalid/oversize images before spending a PIN attempt or touching the chip. */
public final class CardPhoto {
    public static byte[] decode(Object value) {
        if (!(value instanceof String encoded) || encoded.length() > 5464 || encoded.isEmpty())
            throw invalid();
        try {
            byte[] bytes = Base64.getDecoder().decode(encoded);
            if (bytes.length < 4
                    || bytes.length > 4096
                    || (bytes[0] & 255) != 255
                    || (bytes[1] & 255) != 216
                    || (bytes[bytes.length - 2] & 255) != 255
                    || (bytes[bytes.length - 1] & 255) != 217) throw invalid();
            try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
                var readers = ImageIO.getImageReaders(input);
                if (!readers.hasNext()) throw invalid();
                var reader = readers.next();
                try {
                    reader.setInput(input, true, true);
                    int width = reader.getWidth(0), height = reader.getHeight(0);
                    if (!reader.getFormatName().equalsIgnoreCase("JPEG")
                            || width < 1
                            || height < 1
                            || width > 512
                            || height > 512
                            || reader.read(0) == null) throw invalid();
                } finally {
                    reader.dispose();
                }
            }
            return bytes;
        } catch (java.io.IOException | IllegalArgumentException e) {
            throw invalid();
        }
    }

    private static CardException invalid() {
        return new CardException(
                "Ảnh phải là JPEG hợp lệ, tối đa 4096 byte và 512 × 512 pixel.", 400, null, null);
    }
}
