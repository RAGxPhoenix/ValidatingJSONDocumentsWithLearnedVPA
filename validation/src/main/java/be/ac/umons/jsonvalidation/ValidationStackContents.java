/*
 * ValidatingJSONDocumentsWithLearnedVPA - Learning a visibly pushdown automaton
 * from a JSON schema, and using it to validate JSON documents.
 *
 * Copyright 2022 University of Mons, University of Antwerp
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package be.ac.umons.jsonvalidation;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

import javax.annotation.Nullable;

import be.ac.umons.jsonvalidation.graph.NodeInGraph;

/**
 * The stack used in a {@link ValidationState}.
 * 
 * <p>
 * It contains a set with the source-to-reached locations before the call
 * symbol, the call symbol, the set with all the keys seen so far, a set of
 * nodes to reject in the graph, and a pointer to the rest of the stack.
 * </p>
 * 
 * @author Gaëtan Staquet
 */
class ValidationStackContents<L> {
    private final Set<PairSourceToReached<L>> sourceToReachedLocationsBeforeCall;
    private final JSONSymbol callSymbol;
    private final Set<JSONSymbol> seenKeys = new LinkedHashSet<>();
    private final Set<NodeInGraph<L>> rejectedNodes = new LinkedHashSet<>();
    private JSONSymbol currentKey = null;
    private @Nullable final ValidationStackContents<L> rest;

    // B4: independent runtime state for each array frame.
    private final ArrayValidationConstraints arrayConstraints;
    private final String path;
    private int arrayItemsSeen = 0;
    private boolean expectingArrayElement;

    private ValidationStackContents(final Set<PairSourceToReached<L>> sourceToReachedLocations,
            final JSONSymbol symbol, final @Nullable ValidationStackContents<L> rest,
            final ArrayValidationConstraints arrayConstraints, final String path) {
        this.sourceToReachedLocationsBeforeCall = sourceToReachedLocations;
        this.callSymbol = symbol;
        this.rest = rest;
        this.arrayConstraints = arrayConstraints;
        this.path = path;
        this.expectingArrayElement = symbol.equals(JSONSymbol.openingBracketSymbol);
    }

    public boolean addKey(JSONSymbol key) {
        currentKey = key;
        return seenKeys.add(key);
    }

    public Set<PairSourceToReached<L>> peekSourceToReachedLocationsBeforeCall() {
        return sourceToReachedLocationsBeforeCall;
    }

    public Set<L> peekReachedLocationsBeforeCall() {
        // @formatter:off
        return sourceToReachedLocationsBeforeCall.stream()
            .map(pair -> pair.getReachedLocation())
            .collect(Collectors.toSet());
        // @formatter:on
    }

    public JSONSymbol peekCallSymbol() {
        return callSymbol;
    }

    public Set<NodeInGraph<L>> peekRejectedNodes() {
        return rejectedNodes;
    }

    public void markRejected(NodeInGraph<L> node) {
        rejectedNodes.add(node);
    }

    public Set<JSONSymbol> peekSeenKeys() {
        return seenKeys;
    }

    public JSONSymbol peekCurrentKey() {
        return currentKey;
    }

    // B4: identify array frames without changing object-frame behavior.
    public boolean isArrayFrame() {
        return callSymbol.equals(JSONSymbol.openingBracketSymbol);
    }

    /**
     * Records the beginning of one direct element of this array.
     * Nested objects and arrays count as one element each.
     */
    public boolean startArrayElement() {
        if (!isArrayFrame()) {
            return true;
        }
        if (!expectingArrayElement) {
            return false;
        }

        arrayItemsSeen++;
        expectingArrayElement = false;

        final ArrayValidationConstraints.Bounds bounds =
                arrayConstraints == null ? null : arrayConstraints.forPath(path);
        return bounds == null || arrayItemsSeen <= bounds.getMaxItems();
    }

    /** Marks the next array value as the beginning of a new element. */
    public void markArrayComma() {
        if (isArrayFrame()) {
            expectingArrayElement = true;
        }
    }

    /** Checks the lower cardinality bound when this array closes. */
    public boolean satisfiesMinItems() {
        final ArrayValidationConstraints.Bounds bounds =
                arrayConstraints == null ? null : arrayConstraints.forPath(path);
        return !isArrayFrame() || bounds == null
                || arrayItemsSeen >= bounds.getMinItems();
    }

    public int getArrayItemsSeen() {
        return arrayItemsSeen;
    }

    /**
     * Returns the JSON Pointer path of the next value in this container.
     */
    public String getPathForNextValue() {
        if (callSymbol.equals(JSONSymbol.openingCurlyBraceSymbol)) {
            if (currentKey == null) {
                return path;
            }

            final String token = currentKey.toString();
            final String key = token.startsWith("\"") && token.endsWith("\":")
                    && token.length() >= 3
                    ? token.substring(1, token.length() - 2) : token;

            return path + "/" + key.replace("~", "~0").replace("/", "~1");
        }

        if (isArrayFrame()) {
            return path + "/" + Math.max(0, arrayItemsSeen - 1);
        }

        return path;
    }


    public @Nullable ValidationStackContents<L> pop() {
        return rest;
    }

    public static <L> ValidationStackContents<L> push(final Set<PairSourceToReached<L>> sourceToReachedLocations,
            final JSONSymbol symbol, final ValidationStackContents<L> rest) {
        return push(sourceToReachedLocations, symbol, rest, null, "");
    }

    public static <L> ValidationStackContents<L> push(final Set<PairSourceToReached<L>> sourceToReachedLocations,
            final JSONSymbol symbol, final ValidationStackContents<L> rest,
            final ArrayValidationConstraints arrayConstraints) {
        return push(sourceToReachedLocations, symbol, rest, arrayConstraints, "");
    }

    public static <L> ValidationStackContents<L> push(final Set<PairSourceToReached<L>> sourceToReachedLocations,
            final JSONSymbol symbol, final ValidationStackContents<L> rest,
            final ArrayValidationConstraints arrayConstraints, final String path) {
        return new ValidationStackContents<>(
                sourceToReachedLocations, symbol, rest, arrayConstraints, path);
    }
}
