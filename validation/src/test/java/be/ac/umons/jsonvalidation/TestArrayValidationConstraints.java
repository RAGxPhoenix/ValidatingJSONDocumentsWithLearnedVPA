package be.ac.umons.jsonvalidation;

import org.json.JSONObject;
import org.testng.Assert;
import org.testng.annotations.Test;

import net.automatalib.automata.vpda.DefaultOneSEVPA;
import net.automatalib.words.WordBuilder;

import be.ac.umons.jsonschematools.JSONSchema;
import be.ac.umons.jsonschematools.JSONSchemaStore;

public class TestArrayValidationConstraints {

    @Test
    public void testNestedArrayConstraintsExtractedFromSchema() throws Exception {

        final String schemaText =
                "{"
                + "\"type\":\"object\","
                + "\"properties\":{"
                +   "\"students\":{"
                +     "\"type\":\"array\","
                +     "\"items\":{"
                +       "\"type\":\"object\","
                +       "\"properties\":{"
                +         "\"scores\":{"
                +           "\"type\":\"array\","
                +           "\"minItems\":2,"
                +           "\"maxItems\":5"
                +         "}"
                +       "}"
                +     "}"
                +   "}"
                + "}"
                + "}";

        final JSONSchema schema = new JSONSchemaStore()
                .loadFromJSONObject(new JSONObject(schemaText));

        final ArrayValidationConstraints constraints =
                ArrayValidationConstraints.fromSchema(schema);

        // The students array is discovered at its property path.
        final ArrayValidationConstraints.Bounds students =
                constraints.forPath("/students");

        Assert.assertNotNull(students);
        Assert.assertEquals(students.getMinItems(), 0);
        Assert.assertEquals(students.getMaxItems(), Integer.MAX_VALUE);

        // The scores array is discovered through an arbitrary array element.
        final ArrayValidationConstraints.Bounds scores =
                constraints.forPath("/students/0/scores");

        Assert.assertNotNull(scores);
        Assert.assertEquals(scores.getMinItems(), 2);
        Assert.assertEquals(scores.getMaxItems(), 5);

        // A non-array path has no extracted constraint.
        Assert.assertNull(constraints.forPath("/unknown"));
    }

    @Test
    public void testSchemaDerivedConstraintsEnforcedByAutomaton() throws Exception {

        final DefaultOneSEVPA<JSONSymbol> automaton =
                Automata.constructAutomatonWithArrays();

        final WordBuilder<JSONSymbol> builder = new WordBuilder<>();

        builder.add(JSONSymbol.openingCurlyBraceSymbol);
        builder.add(JSONSymbol.toSymbol("k1"));
        builder.add(JSONSymbol.openingBracketSymbol);
        builder.add(JSONSymbol.integerSymbol);
        builder.add(JSONSymbol.commaSymbol);
        builder.add(JSONSymbol.openingCurlyBraceSymbol);
        builder.add(JSONSymbol.toSymbol("k2"));
        builder.add(JSONSymbol.stringSymbol);
        builder.add(JSONSymbol.closingCurlyBraceSymbol);
        builder.add(JSONSymbol.commaSymbol);
        builder.add(JSONSymbol.openingBracketSymbol);
        builder.add(JSONSymbol.trueSymbol);
        builder.add(JSONSymbol.closingBracketSymbol);
        builder.add(JSONSymbol.commaSymbol);
        builder.add(JSONSymbol.trueSymbol);
        builder.add(JSONSymbol.closingBracketSymbol);
        builder.add(JSONSymbol.commaSymbol);
        builder.add(JSONSymbol.toSymbol("k2"));
        builder.add(JSONSymbol.stringSymbol);
        builder.add(JSONSymbol.closingCurlyBraceSymbol);

        final net.automatalib.words.Word<JSONSymbol> document =
                builder.toWord();

        final JSONSchema restrictiveSchema = new JSONSchemaStore()
                .loadFromJSONObject(new JSONObject(
                        "{\"type\":\"object\",\"properties\":{"
                        + "\"k1\":{\"type\":\"array\",\"maxItems\":3}"
                        + "}}"));

        final JSONSchema permissiveSchema = new JSONSchemaStore()
                .loadFromJSONObject(new JSONObject(
                        "{\"type\":\"object\",\"properties\":{"
                        + "\"k1\":{\"type\":\"array\",\"maxItems\":4}"
                        + "}}"));

        Assert.assertFalse(new ValidationByAutomaton<>(
                automaton,
                ArrayValidationConstraints.fromSchema(restrictiveSchema))
                .accepts(document));

        Assert.assertTrue(new ValidationByAutomaton<>(
                automaton,
                ArrayValidationConstraints.fromSchema(permissiveSchema))
                .accepts(document));
    }

}
