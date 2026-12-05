package be.ac.umons.jsonvalidation;

import java.util.Set;

import javax.annotation.Nullable;

import be.ac.umons.jsonvalidation.graph.NodeInGraph;

/**
 * Stack implementation used only when array cardinality constraints exist.
 *
 * Keeps array-specific state out of ordinary VPA stack frames.
 */
final class ArrayAwareValidationStackContents<L>
        extends ValidationStackContents<L> {

    private final ArrayValidationConstraints.Bounds arrayBounds;
    private final String path;
    private int arrayItemsSeen;
    private boolean expectingArrayElement;

    ArrayAwareValidationStackContents(
            final Set<PairSourceToReached<L>> sourceToReachedLocations,
            final JSONSymbol symbol,
            final @Nullable ValidationStackContents<L> rest,
            final ArrayValidationConstraints constraints,
            final String path) {

        super(sourceToReachedLocations, symbol, rest);

        this.path = path;
        this.arrayBounds = isArrayFrame()
                ? constraints.forPath(path) : null;
        this.expectingArrayElement = isArrayFrame();
    }

    @Override
    public boolean startArrayElement() {
        if (!isArrayFrame()) {
            return true;
        }

        if (!expectingArrayElement) {
            return false;
        }

        arrayItemsSeen++;
        expectingArrayElement = false;

        return arrayBounds == null
                || arrayItemsSeen <= arrayBounds.getMaxItems();
    }

    @Override
    public void markArrayComma() {
        if (isArrayFrame()) {
            expectingArrayElement = true;
        }
    }

    @Override
    public boolean satisfiesMinItems() {
        return !isArrayFrame() || arrayBounds == null
                || arrayItemsSeen >= arrayBounds.getMinItems();
    }

    @Override
    public int getArrayItemsSeen() {
        return arrayItemsSeen;
    }

    @Override
    public String getPathForNextValue() {
        final JSONSymbol callSymbol = peekCallSymbol();

        if (callSymbol.equals(JSONSymbol.openingCurlyBraceSymbol)) {
            final JSONSymbol currentKey = peekCurrentKey();

            if (currentKey == null) {
                return path;
            }

            final String token = currentKey.toString();
            final String key = token.startsWith("\"")
                    && token.endsWith("\":")
                    && token.length() >= 3
                    ? token.substring(1, token.length() - 2) : token;

            return path + "/"
                    + key.replace("~", "~0").replace("/", "~1");
        }

        if (isArrayFrame()) {
            return path + "/" + Math.max(0, arrayItemsSeen - 1);
        }

        return path;
    }
}
