package be.ac.umons.jsonvalidation;

import java.util.regex.Pattern;

import org.json.JSONObject;

/**
 * Checks concrete scalar values in flat and nested student JSON documents.
 *
 * Scalar validation remains independent of the learned VPA.
 */
public final class StudentScalarChecker {

    private static final Pattern PHONE_PATTERN =
            Pattern.compile("^[0-9]{10}$");

    private StudentScalarChecker() {
    }

    /**
     * Automatically selects the checker based on document structure.
     */
    public static boolean isValid(final JSONObject document) {

        if (document.has("student") || document.has("academic")) {
            return isValidNestedPerformanceDocument(document);
        }

        return isValidFlatStudentDocument(document);
    }

    /**
     * Original B3 rules for flat student documents.
     */
    private static boolean isValidFlatStudentDocument(
            final JSONObject document) {

        return isValidName(document.opt("name"))
                && isValidAge(document.opt("age"))
                && isValidPhone(document.opt("phone"))
                && isValidGpa(document.opt("gpa"));
    }

    /**
     * B3 rules applied to the corresponding nested paths:
     *
     * student.name: length 2-30
     * student.age: integer, 18-65
     * academic.gpa: number, 0-10
     *
     * No additional rules are invented for other fields.
     */
    private static boolean isValidNestedPerformanceDocument(
            final JSONObject document) {

        final JSONObject student =
                document.optJSONObject("student");

        final JSONObject academic =
                document.optJSONObject("academic");

        if (student == null || academic == null) {
            return false;
        }

        return isValidName(student.opt("name"))
                && isValidAge(student.opt("age"))
                && isValidGpa(academic.opt("gpa"));
    }

    private static boolean isValidName(final Object value) {

        if (!(value instanceof String)) {
            return false;
        }

        final String name = (String) value;
        final int length =
                name.codePointCount(0, name.length());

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