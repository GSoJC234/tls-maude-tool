package mta.user.common;

import java.math.BigInteger;
import java.util.List;

/** User-authored byte values.  The invalid spelling is an assertion, not a validation result. */
public final class ByteValueSyntax {

    private ByteValueSyntax() {
    }

    public static boolean isByteValue(UserTerm term) {
        return term instanceof UserTerm.Call call
                && ("byte".equals(call.name()) || "invalidByte".equals(call.name()));
    }

    public static boolean isHexNumberByteValue(UserTerm term) {
        return term instanceof UserTerm.Call call
                && isByteValue(term)
                && call.arguments().size() == 1
                && call.arguments().get(0) instanceof UserTerm.Atom atom
                && atom.text().matches("0[xX][0-9a-fA-F]+");
    }

    /** Interpret a hex byte literal as a numeric size, not as its byte count. */
    public static int parseTicketSize(UserTerm term) {
        if (!isHexNumberByteValue(term)) {
            throw new IllegalArgumentException("Ticket size expects byte(0x...) or invalidByte(0x...)");
        }
        String hex = ((UserTerm.Atom) ((UserTerm.Call) term).arguments().get(0)).text().substring(2);
        BigInteger size = new BigInteger(hex, 16);
        if (size.compareTo(BigInteger.valueOf(0xFFFF)) <= 0) {
            return size.intValue();
        }
        throw new IllegalArgumentException("Ticket size must fit the TLS uint16 length field: " + term.source());
    }

    public static boolean containsByteValue(UserTerm term) {
        if (isByteValue(term)) {
            return true;
        }
        if (term instanceof UserTerm.Call call) {
            return containsAny(call.arguments());
        }
        if (term instanceof UserTerm.ListTerm list) {
            return containsAny(list.values());
        }
        if (term instanceof UserTerm.BraceTerm brace) {
            return containsAny(brace.values());
        }
        if (term instanceof UserTerm.Dotted dotted) {
            return containsAny(dotted.parts());
        }
        if (term instanceof UserTerm.Indexed indexed) {
            return containsByteValue(indexed.index());
        }
        return false;
    }

    public static boolean containsInvalidByteValue(UserTerm term) {
        if (term instanceof UserTerm.Call call) {
            return "invalidByte".equals(call.name()) || containsAnyInvalid(call.arguments());
        }
        if (term instanceof UserTerm.ListTerm list) {
            return containsAnyInvalid(list.values());
        }
        if (term instanceof UserTerm.BraceTerm brace) {
            return containsAnyInvalid(brace.values());
        }
        if (term instanceof UserTerm.Dotted dotted) {
            return containsAnyInvalid(dotted.parts());
        }
        if (term instanceof UserTerm.Indexed indexed) {
            return containsInvalidByteValue(indexed.index());
        }
        return false;
    }

    public static boolean containsByteReference(UserTerm term) {
        if (term instanceof UserTerm.Call call) {
            if (isByteReference(term)) {
                return true;
            }
            return containsReference(call.arguments());
        }
        if (term instanceof UserTerm.ListTerm list) {
            return containsReference(list.values());
        }
        if (term instanceof UserTerm.BraceTerm brace) {
            return containsReference(brace.values());
        }
        if (term instanceof UserTerm.Dotted dotted) {
            return containsReference(dotted.parts());
        }
        if (term instanceof UserTerm.Indexed indexed) {
            return containsByteReference(indexed.index());
        }
        return false;
    }

    public static boolean isByteReference(UserTerm term) {
        return term instanceof UserTerm.Call call
                && ("byteRef".equals(call.name()) || "invalidByteRef".equals(call.name()));
    }

    public static ByteValue parse(UserTerm term) {
        if (!(term instanceof UserTerm.Call call) || !isByteValue(term)) {
            throw new IllegalArgumentException("Expected byte/invalidByte with quoted hex or a 0x hex number");
        }
        if (call.arguments().size() != 1) {
            throw new IllegalArgumentException(call.name() + " expects exactly one hexadecimal argument");
        }
        UserTerm argument = call.arguments().get(0);
        String hex;
        if (argument instanceof UserTerm.StringLiteral literal) {
            hex = literal.value();
        } else if (isHexNumberByteValue(term)) {
            hex = ((UserTerm.Atom) argument).text().substring(2);
            if ((hex.length() & 1) != 0) {
                hex = "0" + hex;
            }
        } else {
            throw new IllegalArgumentException(call.name()
                    + " expects a quoted hexadecimal string or an unquoted 0x hex number");
        }
        if ((hex.length() & 1) != 0 || !hex.matches("[0-9a-fA-F]*")) {
            throw new IllegalArgumentException(call.name() + " expects an even-length quoted hexadecimal string");
        }
        byte[] bytes = new byte[hex.length() / 2];
        for (int index = 0; index < bytes.length; index++) {
            bytes[index] = (byte) Integer.parseInt(hex.substring(index * 2, index * 2 + 2), 16);
        }
        return new ByteValue(bytes, "invalidByte".equals(call.name()));
    }

    private static boolean containsAny(List<UserTerm> values) {
        return values.stream().anyMatch(ByteValueSyntax::containsByteValue);
    }

    private static boolean containsAnyInvalid(List<UserTerm> values) {
        return values.stream().anyMatch(ByteValueSyntax::containsInvalidByteValue);
    }

    private static boolean containsReference(List<UserTerm> values) {
        return values.stream().anyMatch(ByteValueSyntax::containsByteReference);
    }

    public record ByteValue(byte[] bytes, boolean invalid) {
        public ByteValue {
            bytes = bytes.clone();
        }

        @Override
        public byte[] bytes() {
            return bytes.clone();
        }
    }
}
