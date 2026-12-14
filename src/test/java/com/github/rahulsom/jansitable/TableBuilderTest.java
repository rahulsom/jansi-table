package com.github.rahulsom.jansitable;

import static com.github.rahulsom.jansitable.Column.Alignment.RIGHT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.ByteArrayOutputStream;
import org.junit.jupiter.api.Test;

class TableBuilderTest {

    @Test
    void buildFancyTable() {
        var baos = new ByteArrayOutputStream();

        var table = new TableBuilder()
                .addColumn(30)
                .addColumn(10, RIGHT)
                .writeTo(baos)
                .build();

        table.printHeader()
                .print("Text", "Number")
                .printDivider()
                .print("Hello", 12)
                .printFooter();

        var expectation = """
            ┌────────────────────────────────┬────────────┐
            │ Text                           │     Number │
            ├────────────────────────────────┼────────────┤
            │ Hello                          │         12 │
            └────────────────────────────────┴────────────┘
            """.stripIndent();
        var actual = new String(baos.toByteArray());
        assertEquals(expectation, Field.plain(actual));
    }

    @Test
    void buildBasicTable() {
        var baos = new ByteArrayOutputStream();

        var table = new TableBuilder()
                .basic()
                .addColumn(30)
                .addColumn(10, RIGHT)
                .writeTo(baos)
                .build();

        table.printHeader()
                .print("Text", "Number")
                .printDivider()
                .print("Hello", 12)
                .printFooter();

        var expectation = """
            +--------------------------------+------------+
            | Text                           |     Number |
            +--------------------------------+------------+
            | Hello                          |         12 |
            +--------------------------------+------------+
            """.stripIndent();
        var actual = new String(baos.toByteArray());
        assertEquals(expectation, Field.plain(actual));
    }

    @Test
    void rendersFancyTableWithCustomPaddingAndColoredText() {
        var baos = new ByteArrayOutputStream();
        var table = new TableBuilder()
                .basic()
                .fancy()
                .padding(2)
                .addColumn(3)
                .writeTo(baos)
                .build();

        table.printHeader().print("\u001b[31mX\u001b[0m");
        assertSame(table, table.printFooter());

        var expectation = """
            ┌───────┐
            │  X    │
            └───────┘
            """.stripIndent();
        assertEquals(expectation, Field.plain(baos.toString()));
    }

    @Test
    void rendersBorderlessRowsWithAlignmentAndPadding() {
        var baos = new ByteArrayOutputStream();
        var table = new TableBuilder()
                .borderless()
                .padding(2)
                .addColumn(5)
                .addColumn(3, RIGHT)
                .writeTo(baos)
                .build();

        var result = table.printHeader()
                .print("Item", "Qty")
                .printDivider()
                .print("Pen", 12)
                .printFooter();

        assertSame(table, result);
        assertEquals("Item     Qty%nPen       12%n".formatted(), baos.toString());
    }
}
