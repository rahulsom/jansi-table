package com.github.rahulsom.jansitable;

import static java.util.Comparator.comparingInt;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.joining;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import org.fusesource.jansi.Ansi;
import org.junit.jupiter.api.Test;

class TableRenderingConformanceTest {
    private enum Action {
        BUILD_FIRST,
        ADD_COLUMN,
        CHANGE_PADDING,
        CHANGE_STYLE,
        CHANGE_OUTPUT,
        BUILD_SECOND,
        RENDER_FIRST,
        RENDER_SECOND,
        RENDER_FIRST_AGAIN
    }

    private enum Outcome {
        ACCEPTED,
        REJECTED
    }

    private record RowCounts(int columns, int rejected) {}

    private static final Pattern SGR = Pattern.compile("\u001b\\[([0-9;]*)m");

    @Test
    void renderingMatchesEachTlcTrace() {
        try (var states = TableRenderingState.stream()) {
            var completed = states.filter(TableRenderingState::complete).toList();
            assertEquals(3416, completed.size());
            completed.forEach(this::checkRendering);
        }
    }

    @Test
    void builtTablesKeepTheirSettingsAcrossBuilderReuse() {
        try (var states = BuilderReuseState.stream()) {
            var completed = states.filter(BuilderReuseState::complete).toList();
            assertEquals(168, completed.size(), "Expected every complete builder reuse trace");
            completed.forEach(this::replayBuilderTrace);
        }
    }

    private void replayBuilderTrace(BuilderReuseState state) {
        var firstOutput = new ByteArrayOutputStream();
        var secondOutput = new ByteArrayOutputStream();
        var builder = new TableBuilder().basic().padding(0).addColumn(1).writeTo(firstOutput);
        Table first = null;
        Table second = null;
        for (var label : state.trace()) {
            var action = Action.valueOf(label);
            int firstSize = firstOutput.size();
            int secondSize = secondOutput.size();
            switch (action) {
                case BUILD_FIRST -> first = builder.build();
                case ADD_COLUMN -> builder.addColumn(2);
                case CHANGE_PADDING -> builder.padding(2);
                case CHANGE_STYLE -> builder.borderless();
                case CHANGE_OUTPUT -> builder.writeTo(secondOutput);
                case BUILD_SECOND -> second = builder.build();
                case RENDER_FIRST, RENDER_FIRST_AGAIN -> first.printHeader().print("X");
                case RENDER_SECOND -> second.printHeader().print("X", "Y");
            }
            if (action != Action.RENDER_FIRST && action != Action.RENDER_FIRST_AGAIN) {
                assertEquals(firstSize, firstOutput.size(), state::toString);
            }
            if (action != Action.RENDER_SECOND) {
                assertEquals(secondSize, secondOutput.size(), state::toString);
            }
        }
        var newline = System.lineSeparator();
        assertEquals(modelText(state.firstOutput(), newline), Field.plain(firstOutput.toString()), state::toString);
        assertEquals(modelText(state.secondOutput(), newline), Field.plain(secondOutput.toString()), state::toString);
    }

    @Test
    void rowRejectionMatchesEachStateOfTheProvedModel() {
        try (var states = RowRejectionState.stream()) {
            var traces = states.collect(groupingBy(state -> new RowCounts(state.columnCount(), state.rejectedCount())));
            assertEquals(12, traces.size());
            for (var trace : traces.values()) {
                trace.sort(comparingInt(RowRejectionState::calls));
                assertEquals(
                        List.of(0, 1, 2, 3),
                        trace.stream().map(RowRejectionState::calls).toList());
                replayRejectedRow(trace, true);
                replayRejectedRow(trace, false);
            }
        }
    }

    private static void replayRejectedRow(List<RowRejectionState> trace, boolean fieldOverload) {
        var output = new ByteArrayOutputStream();
        var count = trace.get(0).columnCount();
        var builder = new TableBuilder().basic().padding(0).writeTo(output);
        for (int i = 0; i < count; i++) {
            builder.addColumn(1);
        }
        var table = builder.build();
        assertEquals("", output.toString());
        for (var state : trace.subList(1, trace.size())) {
            var call = state.calls() - 1;
            var attemptedCount = state.attemptedCounts().get(call);
            var marker = state.attemptedMarkers().get(call);
            if (Outcome.valueOf(state.outcomes().get(call)) == Outcome.REJECTED) {
                var before = output.toByteArray();
                assertThrows(
                        IllegalArgumentException.class,
                        () -> printMarkers(table, attemptedCount, marker, fieldOverload),
                        state::toString);
                assertArrayEquals(before, output.toByteArray(), state::toString);
            } else {
                printMarkers(table, attemptedCount, marker, fieldOverload);
            }
            var expected = state.output().stream()
                    .map(rendered -> "|" + (rendered + "|").repeat(count) + System.lineSeparator())
                    .collect(joining());
            assertEquals(expected, Field.plain(output.toString()), state::toString);
        }
    }

    private static void printMarkers(Table table, int count, String marker, boolean fieldOverload) {
        if (fieldOverload) {
            var fields = new Field[count];
            Arrays.fill(fields, new Field(marker));
            table.print(fields);
        } else {
            var values = new Object[count];
            Arrays.fill(values, marker);
            table.print(values);
        }
    }

    @Test
    void ansiStylesStayLocalToTheirFields() {
        var wasEnabled = Ansi.isEnabled();
        Ansi.setEnabled(true);
        try (var states = AnsiIsolationState.stream()) {
            var cases = states.toList();
            assertEquals(160, cases.size());
            for (var state : cases) {
                if (state.bordered()) {
                    checkAnsi(state, new TableBuilder().basic(), '|');
                    checkAnsi(state, new TableBuilder().fancy(), '│');
                } else {
                    checkAnsi(state, new TableBuilder().borderless(), '|');
                }
            }
        } finally {
            Ansi.setEnabled(wasEnabled);
        }
    }

    private static void checkAnsi(AnsiIsolationState state, TableBuilder builder, char separator) {
        var output = new ByteArrayOutputStream();
        var content = state.codes().stream()
                .map(code -> switch (code) {
                    case "red" -> "\u001b[31m";
                    case "bold" -> "\u001b[1m";
                    case "reset" -> "\u001b[0m";
                    default -> throw new IllegalArgumentException("Unknown field style: " + code);
                })
                .collect(joining());
        var firstStyled = state.styledColumn() == 1;
        builder.padding(1)
                .addColumn(2)
                .addColumn(1)
                .writeTo(output)
                .build()
                .print(firstStyled ? content + "A" : "A", firstStyled ? "B" : content + "B")
                .print("C", "D");

        // A following unstyled character exposes any style left active at the end of the table.
        var raw = output.toString().replace(System.lineSeparator(), "\n") + "!";
        var matcher = SGR.matcher(raw);
        var visible = new StringBuilder();
        var styles = new ArrayList<String>();
        String color = "default";
        boolean bold = false;
        for (int i = 0; i < raw.length(); ) {
            if (raw.charAt(i) == '\u001b') {
                matcher.region(i, raw.length());
                if (!matcher.lookingAt()) {
                    throw new AssertionError("Unexpected ANSI sequence at " + i + " in " + state);
                }
                for (var code : matcher.group(1).split(";")) {
                    switch (code) {
                        case "", "0" -> {
                            color = "default";
                            bold = false;
                        }
                        case "1" -> bold = true;
                        case "30" -> color = "black";
                        case "31" -> color = "red";
                        default -> throw new AssertionError("Unexpected SGR code: " + code);
                    }
                }
                i = matcher.end();
            } else {
                visible.append(raw.charAt(i));
                styles.add(bold ? (color.equals("default") ? "bold" : color + "+bold") : color);
                i++;
            }
        }
        assertEquals(modelText(state.visible(), "\n").replace('|', separator), visible.toString(), state::toString);
        assertEquals(state.styles(), styles, state::toString);
    }

    private void checkRendering(TableRenderingState state) {
        var rows = modelText(state.printed(), "\n").split("\n", -1);
        var border = String.join("", state.border());
        if (state.bordered()) {
            assertRendering(
                    state, new TableBuilder().basic(), List.of(border, rows[0], border, rows[1], rows[2], border));
            assertRendering(
                    state,
                    new TableBuilder().fancy(),
                    List.of(
                            fancyBorder(border, "┌┬┐"),
                            rows[0].replace('|', '│'),
                            fancyBorder(border, "├┼┤"),
                            rows[1].replace('|', '│'),
                            rows[2].replace('|', '│'),
                            fancyBorder(border, "└┴┘")));
        } else {
            assertRendering(state, new TableBuilder().borderless(), List.of(rows[0], rows[1], rows[2]));
        }
    }

    private void assertRendering(TableRenderingState state, TableBuilder builder, List<String> lines) {
        var output = new ByteArrayOutputStream();
        builder.padding(state.padding()).writeTo(output);
        var widths = state.widths();
        var fieldWidths = state.fieldWidths();
        var alignments = state.alignments();
        var fields = new Field[widths.size()];
        var fitting = new Field[widths.size()];
        for (int i = 0; i < widths.size(); i++) {
            builder.addColumn(widths.get(i), Column.Alignment.valueOf(alignments.get(i)));
            var marker = "ABC".substring(i, i + 1);
            fields[i] = new Field(marker.repeat(fieldWidths.get(i)));
            fitting[i] = new Field(marker.repeat(Math.min(fieldWidths.get(i), widths.get(i))));
        }

        builder.build()
                .printHeader()
                .print(fitting)
                .printDivider()
                .print(fields)
                .print(fitting)
                .printFooter();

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

    private static String modelText(List<String> tokens, String newline) {
        return tokens.stream()
                .map(token -> token.equals("NL") ? newline : token)
                .collect(joining());
    }
}
