package com.github.rahulsom.jansitable;

import static java.util.stream.Collectors.joining;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.github.rahulsom.formal.support.TlcStates;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.fusesource.jansi.Ansi;
import org.junit.jupiter.api.Test;

class TableRenderingConformanceTest {
    private static final Pattern SGR = Pattern.compile("\u001b\\[([0-9;]*)m");

    @Test
    void renderingMatchesEachTlcTrace() {
        var variables = List.of(
                "widths", "fieldWidths", "alignments", "padding", "bordered", "border", "printed", "rowsPrinted");
        try (var states = TlcStates.stream(dump("TableRendering"), variables)) {
            var completed =
                    states.filter(state -> state.get("rowsPrinted").equals("3")).toList();
            assertEquals(3416, completed.size());
            completed.forEach(this::checkRendering);
        }
    }

    @Test
    void builtTablesKeepTheirSettingsAcrossBuilderReuse() {
        var variables = List.of("trace", "firstOutput", "secondOutput");
        try (var states = TlcStates.stream(dump("BuilderReuse"), variables)) {
            var completed = states.filter(
                            state -> TlcStates.stringTuple(state.get("trace")).contains("renderFirstAgain"))
                    .toList();
            assertEquals(168, completed.size(), "Expected every complete builder reuse trace");
            completed.forEach(this::replayBuilderTrace);
        }
    }

    private void replayBuilderTrace(Map<String, String> state) {
        var firstOutput = new ByteArrayOutputStream();
        var secondOutput = new ByteArrayOutputStream();
        var builder = new TableBuilder().basic().padding(0).addColumn(1).writeTo(firstOutput);
        Table first = null;
        Table second = null;
        for (var action : TlcStates.stringTuple(state.get("trace"))) {
            int firstSize = firstOutput.size();
            int secondSize = secondOutput.size();
            switch (action) {
                case "buildFirst" -> first = builder.build();
                case "addColumn" -> builder.addColumn(2);
                case "changePadding" -> builder.padding(2);
                case "changeStyle" -> builder.borderless();
                case "changeOutput" -> builder.writeTo(secondOutput);
                case "buildSecond" -> second = builder.build();
                case "renderFirst", "renderFirstAgain" -> first.printHeader().print("X");
                case "renderSecond" -> second.printHeader().print("X", "Y");
                default -> throw new AssertionError("Unknown builder action: " + action);
            }
            if (!action.equals("renderFirst") && !action.equals("renderFirstAgain")) {
                assertEquals(firstSize, firstOutput.size(), state::toString);
            }
            if (!action.equals("renderSecond")) {
                assertEquals(secondSize, secondOutput.size(), state::toString);
            }
        }
        var newline = System.lineSeparator();
        assertEquals(
                modelText(state.get("firstOutput"), newline), Field.plain(firstOutput.toString()), state::toString);
        assertEquals(
                modelText(state.get("secondOutput"), newline), Field.plain(secondOutput.toString()), state::toString);
    }

    @Test
    void rejectedRowsLeaveOutputUnchanged() {
        var variables = List.of("columnCount", "rejectedCount", "calls", "output", "outcomes");
        try (var states = TlcStates.stream(dump("RowRejection"), variables)) {
            var completed =
                    states.filter(state -> state.get("calls").equals("3")).toList();
            assertEquals(12, completed.size());
            for (var state : completed) {
                replayRejectedRow(state, true);
                replayRejectedRow(state, false);
            }
        }
    }

    private static void replayRejectedRow(Map<String, String> state, boolean fieldOverload) {
        var output = new ByteArrayOutputStream();
        var count = Integer.parseInt(state.get("columnCount"));
        var rejectedCount = Integer.parseInt(state.get("rejectedCount"));
        var builder = new TableBuilder().basic().padding(0).writeTo(output);
        for (int i = 0; i < count; i++) {
            builder.addColumn(1);
        }
        var table = builder.build();
        var markers = TlcStates.stringTuple(state.get("output")).iterator();
        var expected = new StringBuilder();
        for (var outcome : TlcStates.stringTuple(state.get("outcomes"))) {
            if (outcome.equals("rejected")) {
                var before = output.toByteArray();
                assertThrows(
                        IllegalArgumentException.class,
                        () -> printMarkers(table, rejectedCount, "X", fieldOverload),
                        state::toString);
                assertArrayEquals(before, output.toByteArray(), state::toString);
            } else {
                var marker = markers.next();
                printMarkers(table, count, marker, fieldOverload);
                expected.append("|" + (marker + "|").repeat(count)).append(System.lineSeparator());
                assertEquals(expected.toString(), Field.plain(output.toString()), state::toString);
            }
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
        var variables = List.of("bordered", "styledColumn", "codes", "visible", "styles");
        try (var states = TlcStates.stream(dump("AnsiIsolation"), variables)) {
            var cases = states.toList();
            assertEquals(160, cases.size());
            for (var state : cases) {
                if (state.get("bordered").equals("TRUE")) {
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

    private static void checkAnsi(Map<String, String> state, TableBuilder builder, char separator) {
        var output = new ByteArrayOutputStream();
        var content = TlcStates.stringTuple(state.get("codes")).stream()
                .map(code -> switch (code) {
                    case "red" -> "\u001b[31m";
                    case "bold" -> "\u001b[1m";
                    case "reset" -> "\u001b[0m";
                    default -> throw new AssertionError("Unknown field style: " + code);
                })
                .collect(joining());
        var firstStyled = state.get("styledColumn").equals("1");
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
        assertEquals(
                modelText(state.get("visible"), "\n").replace('|', separator), visible.toString(), state::toString);
        assertEquals(TlcStates.stringTuple(state.get("styles")), styles, state::toString);
    }

    private void checkRendering(Map<String, String> state) {
        var rows = modelText(state.get("printed"), "\n").split("\n", -1);
        var border = String.join("", TlcStates.stringTuple(state.get("border")));
        if (state.get("bordered").equals("TRUE")) {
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

    private void assertRendering(Map<String, String> state, TableBuilder builder, List<String> lines) {
        var output = new ByteArrayOutputStream();
        builder.padding(Integer.parseInt(state.get("padding"))).writeTo(output);
        var widths = intTuple(state.get("widths"));
        var fieldWidths = intTuple(state.get("fieldWidths"));
        var alignments = TlcStates.stringTuple(state.get("alignments"));
        var fields = new Field[widths.length];
        var fitting = new Field[widths.length];
        for (int i = 0; i < widths.length; i++) {
            builder.addColumn(widths[i], Column.Alignment.valueOf(alignments.get(i)));
            var marker = "ABC".substring(i, i + 1);
            fields[i] = new Field(marker.repeat(fieldWidths[i]));
            fitting[i] = new Field(marker.repeat(Math.min(fieldWidths[i], widths[i])));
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

    private static Path dump(String model) {
        return Path.of(System.getProperty("formal.tlaplus.exportDirectory")).resolve(model + ".states.dump");
    }

    private static String modelText(String tuple, String newline) {
        return TlcStates.stringTuple(tuple).stream()
                .map(token -> token.equals("NL") ? newline : token)
                .collect(joining());
    }

    private static int[] intTuple(String value) {
        return Arrays.stream(value.substring(2, value.length() - 2).split(","))
                .map(String::strip)
                .mapToInt(Integer::parseInt)
                .toArray();
    }
}
