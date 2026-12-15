package com.github.rahulsom.jansitable;

import static com.github.rahulsom.jansitable.Column.Alignment.RIGHT;
import static org.fusesource.jansi.Ansi.Color.BLACK;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import org.fusesource.jansi.Ansi;

/**
 * Renders a table to a PrintStream.
 *
 * @author Rahul Somasunderam
 */
public class Table {
    private final List<Column> columns;
    private final int padding;
    private final PrintStream out;
    private final Characters characters;

    Table(List<Column> columns, int padding, PrintStream out, Characters characters) {
        this.columns = columns;
        this.padding = padding;
        this.out = out;
        this.characters = characters;
    }

    record Characters(String[] intersections, char hBorder, char vBorder) {}

    static final Characters FANCY = new Characters(new String[] {"┌┬┐", "├┼┤", "└┴┘"}, '─', '│');
    static final Characters BASIC = new Characters(new String[] {"+++", "+++", "+++"}, '-', '|');
    static final Characters BORDERLESS = new Characters(new String[0], ' ', ' ');

    /**
     * Prints the top border when the table has borders.
     *
     * @return The table
     */
    public Table printHeader() {
        return line(0);
    }

    /**
     * Prints a divider when the table has borders.
     *
     * @return The table
     */
    public Table printDivider() {
        return line(1);
    }

    /**
     * Prints the bottom border when the table has borders.
     *
     * @return The table
     */
    public Table printFooter() {
        return line(2);
    }

    private static String repeat(char c, int times) {
        return String.valueOf(c).repeat(Math.max(0, times));
    }

    private Table line(int intersection) {
        if (characters == BORDERLESS) {
            return this;
        }
        String chars = characters.intersections[intersection];
        Ansi ansi = Ansi.ansi().fg(BLACK);
        for (int i = 0; i <= columns.size(); i++) {
            if (i == 0) {
                ansi.a(chars.charAt(0)).a(repeat(this.characters.hBorder, columns.get(i).width + padding));
            } else if (i == columns.size()) {
                ansi.a(repeat(this.characters.hBorder, padding)).a(chars.charAt(2));
            } else {
                ansi.a(repeat(this.characters.hBorder, padding))
                        .a(chars.charAt(1))
                        .a(repeat(this.characters.hBorder, columns.get(i).width + padding));
            }
        }
        out.println(ansi.reset().toString());
        return this;
    }

    /**
     * Prints a row in the table.
     *
     * @param data The data to print
     * @return The table
     * @throws IllegalArgumentException if the row does not have one value per column
     */
    public Table print(Object... data) {
        requireFieldCount(data.length);
        List<Field> list = new ArrayList<>();
        for (Object it : data) {
            list.add(it instanceof Field ? (Field) it : new Field(it.toString()));
        }
        Field[] fields = list.toArray(new Field[0]);
        return print(fields);
    }

    /**
     * Prints a row in the table.
     *
     * @param data The data to print
     * @return The table
     * @throws IllegalArgumentException if the row does not have one field per column
     */
    public Table print(Field... data) {
        requireFieldCount(data.length);
        Ansi ansi = Ansi.ansi();
        boolean bordered = characters != BORDERLESS;
        String columnPadding = repeat(' ', padding);
        for (int i = 0; i < columns.size(); i++) {
            if (bordered) {
                ansi.fg(BLACK).a(characters.vBorder).reset();
            }
            if (bordered || i > 0) {
                ansi.a(columnPadding);
            }
            Column column = columns.get(i);
            Field field = data[i];
            int cellPadding = column.width - field.width;
            if (column.alignment == RIGHT) {
                ansi.a(repeat(' ', cellPadding));
            }
            ansi.a(field.content);
            // Jansi does not track style changes embedded in field text.
            if (field.content.indexOf('\u001b') >= 0) {
                ansi.reset();
            }
            if (column.alignment != RIGHT) {
                ansi.a(repeat(' ', cellPadding));
            }
            if (bordered || i < columns.size() - 1) {
                ansi.a(columnPadding);
            }
        }
        if (bordered) {
            ansi.fg(BLACK).a(characters.vBorder).reset();
        }
        out.println(ansi);
        return this;
    }

    private void requireFieldCount(int count) {
        if (count != columns.size()) {
            throw new IllegalArgumentException("Expected " + columns.size() + " fields but got " + count);
        }
    }
}
