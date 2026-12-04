package be.ac.umons.jsonvalidation;

import java.math.BigInteger;
import java.util.Iterator;

import org.json.JSONArray;
import org.json.JSONObject;

import be.ac.umons.jsonschematools.AbstractConstants;

/**
 * Creates an abstract copy of a concrete student JSON document.
 *
 * The original document is never modified.
 */
public final class StudentDocumentAbstraction {

    private StudentDocumentAbstraction() {
    }

    public static JSONObject toAbstractDocument(final JSONObject concreteDocument) {
        final JSONObject abstractDocument = new JSONObject();

        for (final String key : concreteDocument.keySet()) {
            abstractDocument.put(
                    key,
                    abstractValue(concreteDocument.get(key)));
        }

        return abstractDocument;
    }

    private static Object abstractValue(final Object value) {
        if (value instanceof JSONObject) {
            return toAbstractDocument((JSONObject) value);
        }

        if (value instanceof JSONArray) {
            final JSONArray source = (JSONArray) value;
            final JSONArray result = new JSONArray();

            for (int i = 0; i < source.length(); i++) {
                result.put(abstractValue(source.get(i)));
            }

            return result;
        }

        if (value instanceof String) {
            return AbstractConstants.stringConstant;
        }

        if (value instanceof Number) {
            if (isInteger(value)) {
                return AbstractConstants.integerConstant;
            }

            return AbstractConstants.numberConstant;
        }

        // Preserve booleans and JSON null.
        return value;
    }

    private static boolean isInteger(final Object value) {
        return value instanceof Byte
                || value instanceof Short
                || value instanceof Integer
                || value instanceof Long
                || value instanceof BigInteger;
    }
}
