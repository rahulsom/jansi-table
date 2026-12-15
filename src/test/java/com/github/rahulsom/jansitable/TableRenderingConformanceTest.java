package com.github.rahulsom.jansitable;

import static java.util.stream.Collectors.joining;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.rahulsom.formal.support.TlcStates;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TableRenderingConformanceTest {
    @Test
    void renderingMatchesEachTlcState() {
        var dump = Path.of(System.getProperty("formal.tlaplus.exportDirectory")).resolve("TableRendering.states.dump");
        var variables = List.of("widths", "fieldWidths", "alignments", "padding", "bordered", "row", "border");
        try (var states = TlcStates.stream(dump, variables)) {
            states.forEach(this::checkRendering);
        }
    }

    @Test
    void builtTablesKeepTheirLayoutsAcrossBuilderReuse() {
        var dump = Path.of(System.getProperty("formal.tlaplus.exportDirectory")).resolve("BuilderReuse.states.dump");
        var variables = List.of("trace", "builderLayout", "firstRendered", "secondRendered");
        try (var states = TlcStates.stream(dump, variables)) {
            var completed = states.filter(state -> !state.get("firstRendered").equals("<<>>")
                            && !state.get("secondRendered").equals("<<>>"))
                    .toList();
            assertEquals(4, completed.size(), "Expected every complete builder reuse trace");
            completed.forEach(this::replayBuilderTrace);
        }
    }

    private void replayBuilderTrace(Map<String, String> state) {
        var output = new ByteArrayOutputStream();
        var widths = intTuple(state.get("builderLayout"));
        var builder = new TableBuilder().basic().padding(0).addColumn(widths[0]).writeTo(output);
        Table first = null;
        Table second = null;
        for (var action : TlcStates.stringTuple(state.get("trace"))) {
            switch (action) {
                case "buildFirst" -> first = builder.build();
                case "addColumn" -> builder.addColumn(widths[1]);
                case "buildSecond" -> second = builder.build();
                case "renderFirst" -> assertHeader(first, output, state.get("firstRendered"), state.get("trace"));
                case "renderSecond" -> assertHeader(second, output, state.get("secondRendered"), state.get("trace"));
                default -> throw new AssertionError("Unknown builder action: " + action);
            }
        }
    }

    private static void assertHeader(Table table, ByteArrayOutputStream output, String layout, String trace) {
        output.reset();
        table.printHeader();
        var expected = Arrays.stream(intTuple(layout))
                .mapToObj(width -> "-".repeat(width))
                .collect(joining("+", "+", "+" + System.lineSeparator()));
        assertEquals(expected, Field.plain(output.toString()), trace);
    }

    private void checkRendering(Map<String, String> state) {
        var row = String.join("", TlcStates.stringTuple(state.get("row")));
        var border = String.join("", TlcStates.stringTuple(state.get("border")));
        if (state.get("bordered").equals("TRUE")) {
            assertRendering(state, new TableBuilder().basic(), List.of(border, row, border, row, border));
            var fancyRow = row.replace('|', '│');
            assertRendering(
                    state,
                    new TableBuilder().fancy(),
                    List.of(
                            fancyBorder(border, "┌┬┐"),
                            fancyRow,
                            fancyBorder(border, "├┼┤"),
                            fancyRow,
                            fancyBorder(border, "└┴┘")));
        } else {
            assertRendering(state, new TableBuilder().borderless(), List.of(row, row));
        }
    }

    private void assertRendering(Map<String, String> state, TableBuilder builder, List<String> lines) {
        var output = new ByteArrayOutputStream();
        builder.padding(Integer.parseInt(state.get("padding"))).writeTo(output);
        var widths = intTuple(state.get("widths"));
        var fieldWidths = intTuple(state.get("fieldWidths"));
        var alignments = TlcStates.stringTuple(state.get("alignments"));
        var fields = new Field[widths.length];
        for (int i = 0; i < widths.length; i++) {
            builder.addColumn(widths[i], Column.Alignment.valueOf(alignments.get(i)));
            fields[i] = new Field("AB".substring(i, i + 1).repeat(fieldWidths[i]));
        }

        builder.build().printHeader().print(fields).printDivider().print(fields).printFooter();

        var newline = System.lineSeparator();
        var expected = String.join(newline, lines) + newline;
        assertEquals(expected, Field.plain(output.toString()), state::toString);
    }

    private static String fancyBorder(String border, String intersections) {
        return intersections.charAt(0)
                + border.substring(1, border.length() - 1)
                        .replace('+', intersections.charAt(1))
                        .replace('-', '─')
                + intersections.charAt(2);
    }

    private static int[] intTuple(String value) {
        return Arrays.stream(value.substring(2, value.length() - 2).split(","))
                .map(String::strip)
                .mapToInt(Integer::parseInt)
                .toArray();
    }
}
