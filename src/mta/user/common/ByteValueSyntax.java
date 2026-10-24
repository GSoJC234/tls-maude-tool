package mta.user.common;

import java.util.List;

/** User-authored byte values.  The invalid spelling is an assertion, not a validation result. */
public final class ByteValueSyntax {

    private ByteValueSyntax() {
    }

    public static boolean isByteValue(UserTerm term) {
        return term instanceof UserTerm.Call call
                && ("byte".equals(call.name()) || "invalidByte".equals(call.name()));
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
            throw new IllegalArgumentException("Expected byte(\"hex\") or invalidByte(\"hex\")");
        }
        if (call.arguments().size() != 1
                || !(call.arguments().get(0) instanceof UserTerm.StringLiteral literal)) {
            throw new IllegalArgumentException(call.name() + " expects exactly one quoted hexadecimal string");
        }
        String hex = literal.value();
        if ((hex.length() & 1) != 0 || !hex.matches("[0-9a-fA-F]*")) {
            throw new IllegalArgumentException(call.name() + " expects an even-length hexadecimal string without 0x");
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
