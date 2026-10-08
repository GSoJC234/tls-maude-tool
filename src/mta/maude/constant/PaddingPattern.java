package mta.maude.constant;

public enum PaddingPattern {
    ZERO,
    NON_ZERO;

    public static String title() {
        return "PaddingPattern";
    }

    /** Materializes the exact payload bytes requested by the generated scenario. */
    public byte[] toBytes(int length) {
        if (length < 0 || length > 0xFFFF) {
            throw new IllegalArgumentException("Padding length must fit in an unsigned 16-bit value");
        }
        if (this == NON_ZERO && length == 0) {
            throw new IllegalArgumentException("Non-zero padding requires at least one byte");
        }

        byte[] bytes = new byte[length];
        if (this == NON_ZERO) {
            bytes[length - 1] = 0x01;
        }
        return bytes;
    }

    public String maudeTerm() {
        return switch (this) {
            case ZERO -> "zero";
            case NON_ZERO -> "non-zero";
        };
    }
}
