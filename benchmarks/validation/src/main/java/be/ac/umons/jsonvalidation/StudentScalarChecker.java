package be.ac.umons.jsonvalidation;

import java.util.regex.Pattern;

import org.json.JSONObject;

/**
 * Checks concrete scalar values in a student JSON document.
 *
 * These checks are deliberately separate from the learned VPA.
 */
public final class StudentScalarChecker {

    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^[0-9]{10}$");

    private StudentScalarChecker() {
    }

    public static boolean isValid(final JSONObject document) {
        return isValidName(document.opt("name"))
                && isValidAge(document.opt("age"))
                && isValidPhone(document.opt("phone"))
                && isValidGpa(document.opt("gpa"));
    }

    private static boolean isValidName(final Object value) {
        if (!(value instanceof String)) {
            return false;
        }

        final String name = (String) value;
        final int length = name.codePointCount(0, name.length());

        return length >= 2 && length <= 30;
    }

    private static boolean isValidAge(final Object value) {
        if (!(value instanceof Number)) {
            return false;
        }

        final double age = ((Number) value).doubleValue();

        return Double.isFinite(age)
                && age == Math.rint(age)
                && age >= 18
                && age <= 65;
    }

    private static boolean isValidPhone(final Object value) {
        return value instanceof String
                && PHONE_PATTERN.matcher((String) value).matches();
    }

    private static boolean isValidGpa(final Object value) {
        if (!(value instanceof Number)) {
            return false;
        }

        final double gpa = ((Number) value).doubleValue();

        return Double.isFinite(gpa)
                && gpa >= 0
                && gpa <= 10;
    }
}
