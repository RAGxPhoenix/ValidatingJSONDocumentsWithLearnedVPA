package be.ac.umons.jsonvalidation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.LinkedHashSet;

import be.ac.umons.jsonschematools.JSONSchema;
import be.ac.umons.jsonschematools.JSONSchemaException;
import be.ac.umons.jsonschematools.JSONSchemaStore;

/**
 * Cardinality constraints for arrays, optionally selected by JSON Pointer path.
 *
 * A complete path segment "*" matches any single path segment.
 */
public final class ArrayValidationConstraints {

    private final Bounds defaultBounds;
    private final Map<String, Bounds> pathBounds;
    private final List<CompiledPathBounds> wildcardPathBounds;

    /**
     * Applies the same bounds to every array.
     */
    public ArrayValidationConstraints(final int minItems, final int maxItems) {
        this(new Bounds(minItems, maxItems), Collections.emptyMap());
    }

    /**
     * Applies bounds to matching JSON Pointer paths.
     * A "*" segment matches one path segment.
     */
    public ArrayValidationConstraints(final Map<String, Bounds> pathBounds) {
        this(null, pathBounds);
    }

    private ArrayValidationConstraints(
            final Bounds defaultBounds,
            final Map<String, Bounds> pathBounds) {

        if (pathBounds == null) {
            throw new IllegalArgumentException("Path constraints cannot be null");
        }

        for (Map.Entry<String, Bounds> entry : pathBounds.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                throw new IllegalArgumentException(
                        "Path constraints cannot contain null keys or values");
            }
        }

        this.defaultBounds = defaultBounds;
        this.pathBounds = Collections.unmodifiableMap(
                new LinkedHashMap<>(pathBounds));

        final List<CompiledPathBounds> compiled = new ArrayList<>();

        for (Map.Entry<String, Bounds> entry : this.pathBounds.entrySet()) {
            final String[] segments = entry.getKey().split("/", -1);
            int specificity = 0;
            boolean hasWildcard = false;

            for (String segment : segments) {
                if ("*".equals(segment)) {
                    hasWildcard = true;
                } else {
                    specificity++;
                }
            }

            if (hasWildcard) {
                compiled.add(new CompiledPathBounds(
                        segments, entry.getValue(), specificity));
            }
        }

        this.wildcardPathBounds = Collections.unmodifiableList(compiled);
    }

    /**
     * Resolves constraints in this order:
     * 1. Exact path match.
     * 2. Most specific matching wildcard path.
     * 3. Default bounds, if configured.
     */
    public Bounds forPath(final String path) {
        final Bounds exact = pathBounds.get(path);

        if (exact != null) {
            return exact;
        }

        if (wildcardPathBounds.isEmpty()) {
            return defaultBounds;
        }

        final String[] pathParts = path.split("/", -1);
        Bounds bestMatch = null;
        int bestSpecificity = -1;

        for (CompiledPathBounds candidate : wildcardPathBounds) {
            if (matches(candidate.segments, pathParts)
                    && candidate.specificity > bestSpecificity) {
                bestSpecificity = candidate.specificity;
                bestMatch = candidate.bounds;
            }
        }

        return bestMatch != null ? bestMatch : defaultBounds;
    }

    private static boolean matches(
            final String[] patternParts,
            final String[] pathParts) {

        if (patternParts.length != pathParts.length) {
            return false;
        }

        for (int i = 0; i < patternParts.length; i++) {
            if (!"*".equals(patternParts[i])
                    && !patternParts[i].equals(pathParts[i])) {
                return false;
            }
        }

        return true;
    }

    private static final class CompiledPathBounds {
        private final String[] segments;
        private final Bounds bounds;
        private final int specificity;

        private CompiledPathBounds(
                final String[] segments,
                final Bounds bounds,
                final int specificity) {
            this.segments = segments;
            this.bounds = bounds;
            this.specificity = specificity;
        }
    }

    /**
     * Extracts array cardinality constraints from declared object properties
     * and single-schema homogeneous items.
     */
    public static ArrayValidationConstraints fromSchema(
            final JSONSchema schema) throws JSONSchemaException {

        if (schema == null) {
            throw new IllegalArgumentException("Schema cannot be null");
        }

        final Map<String, Bounds> extracted = new LinkedHashMap<>();
        final Set<String> recursionStack = new LinkedHashSet<>();

        collectArrayConstraints(schema, "", extracted, recursionStack);

        return new ArrayValidationConstraints(extracted);
    }

    private static void collectArrayConstraints(
            final JSONSchema schema,
            final String path,
            final Map<String, Bounds> extracted,
            final Set<String> recursionStack) throws JSONSchemaException {

        // Use structural identity because JSONSchemaTools creates new
        // wrapper objects when resolving nested schemas and references.
        final String schemaKey = schema.toString();

        if (!recursionStack.add(schemaKey)) {
            return;
        }

        try {
            if (schema.isArray()) {
                final int minItems = schema.getIntOr("minItems", 0);
                final int maxItems = schema.getIntOr(
                        "maxItems", Integer.MAX_VALUE);

                extracted.put(path, new Bounds(minItems, maxItems));

                final List<JSONSchema> itemSchemas = schema.getItemsArray();

                // Multiple schemas are alternatives in JSONSchemaTools 2.0.
                // Combining their nested constraints would be unsound.
                if (itemSchemas.size() == 1
                        && !JSONSchemaStore.isTrueSchema(itemSchemas.get(0))) {
                    collectArrayConstraints(
                            itemSchemas.get(0),
                            path + "/*",
                            extracted,
                            recursionStack);
                }
            }

            if (schema.isObject()) {
                final Map<String, JSONSchema> properties =
                        new LinkedHashMap<>();

                properties.putAll(schema.getRequiredProperties());
                properties.putAll(schema.getNonRequiredProperties());

                for (Map.Entry<String, JSONSchema> entry
                        : properties.entrySet()) {

                    final String escapedKey = entry.getKey()
                            .replace("~", "~0")
                            .replace("/", "~1");

                    collectArrayConstraints(
                            entry.getValue(),
                            path + "/" + escapedKey,
                            extracted,
                            recursionStack);
                }
            }
        } finally {
            recursionStack.remove(schemaKey);
        }
    }

    public boolean hasConstraints() {
        return defaultBounds != null || !pathBounds.isEmpty();
    }

    public int getMinItems() {
        return defaultBounds == null ? 0 : defaultBounds.getMinItems();
    }

    public int getMaxItems() {
        return defaultBounds == null
                ? Integer.MAX_VALUE : defaultBounds.getMaxItems();
    }

    public static final class Bounds {

        private final int minItems;
        private final int maxItems;

        public Bounds(final int minItems, final int maxItems) {

            if (minItems < 0 || maxItems < 0 || minItems > maxItems) {
                throw new IllegalArgumentException(
                        "Invalid array cardinality constraints");
            }

            this.minItems = minItems;
            this.maxItems = maxItems;
        }

        public int getMinItems() {
            return minItems;
        }

        public int getMaxItems() {
            return maxItems;
        }
    }
}
