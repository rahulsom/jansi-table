--------------------------- MODULE TableRendering ---------------------------
(* Checks that text is aligned within each column and that spaces, borders,
   and separators appear in the right places. When a field is wider than its
   column, it shifts the separators to its right only on that row. *)
EXTENDS Naturals, Sequences

VARIABLES widths, fieldWidths, alignments, padding, bordered, border, printed, rowsPrinted, complete

TypeOK ==
  /\ widths \in Seq(Nat)
  /\ fieldWidths \in Seq(Nat)
  /\ alignments \in Seq(STRING)
  /\ padding \in 0..1
  /\ bordered \in BOOLEAN
  /\ border \in Seq(STRING)
  /\ printed \in Seq(STRING)
  /\ rowsPrinted \in 0..3
  /\ complete \in BOOLEAN

(* Each initial state selects a layout and field widths. Column i uses its own
   marker so that the position and order of its content can be checked. *)
Sizes == 0..2
Markers == <<"A", "B", "C">>
Count == Len(widths)
Columns == 1..Count
Repeat(glyph, count) == [j \in 1..count |-> glyph]
Max(a, b) == IF a >= b THEN a ELSE b
CellWidth(i) == Max(widths[i], fieldWidths[i])
Gap == Repeat(" ", padding)

Cell(i, size) ==
  LET content == Repeat(Markers[i], size)
      slack == Repeat(" ", Max(widths[i], size) - size)
  IN IF alignments[i] = "RIGHT" THEN slack \o content ELSE content \o slack

RECURSIVE Join(_, _)
Join(parts, separator) ==
  IF Len(parts) = 1 THEN Head(parts)
  ELSE Head(parts) \o separator \o Join(Tail(parts), separator)

Row(sizes) ==
  LET parts == [i \in Columns |-> Cell(i, sizes[i])]
  IN IF bordered
     THEN <<"|">> \o Gap \o Join(parts, Gap \o <<"|">> \o Gap) \o Gap \o <<"|">>
     ELSE Join(parts, Gap \o Gap)

row == Row(fieldWidths)
fitRow == Row([i \in Columns |-> IF fieldWidths[i] <= widths[i] THEN fieldWidths[i] ELSE widths[i]])
Line(glyphs) == glyphs \o <<"NL">>

Border ==
  IF bordered
  THEN <<"+">> \o Join([i \in Columns |-> Repeat("-", widths[i] + 2 * padding)],
                       <<"+">>) \o <<"+">>
  ELSE <<>>

Init ==
  \E n \in 1..Len(Markers) :
    /\ widths \in (IF n = 3 THEN {<<1, 2, 1>>} ELSE [1..n -> Sizes])
    /\ fieldWidths \in [1..n -> (IF n = 3 THEN 0..3 ELSE Sizes)]
    /\ alignments \in [1..n -> {"LEFT", "RIGHT"}]
    /\ padding \in 0..1
    /\ bordered \in BOOLEAN
    /\ border = Border
    /\ printed = <<>>
    /\ rowsPrinted = 0
    /\ complete = FALSE

Next ==
  /\ UNCHANGED <<widths, fieldWidths, alignments, padding, bordered, border>>
  /\ IF rowsPrinted < 3
     THEN /\ printed' = printed \o Line(IF rowsPrinted = 1 THEN row ELSE fitRow)
          /\ rowsPrinted' = rowsPrinted + 1
          /\ complete' = (rowsPrinted' = 3)
     ELSE UNCHANGED <<printed, rowsPrinted, complete>>

RECURSIVE PrefixWidth(_, _)
PrefixWidth(width, n) == IF n = 0 THEN 0 ELSE width[n] + PrefixWidth(width, n - 1)

RowGeometry ==
  LET edge == IF bordered THEN padding + 1 ELSE 0
      gapWidth == 2 * padding + (IF bordered THEN 1 ELSE 0)
      cellWidths == [i \in Columns |-> CellWidth(i)]
      CellStart(i) == 1 + edge + PrefixWidth(cellWidths, i - 1) + (i - 1) * gapWidth
      ContentStart(i) == CellStart(i) +
        (IF alignments[i] = "RIGHT" THEN CellWidth(i) - fieldWidths[i] ELSE 0)
      ContentColumns(j) ==
        {i \in Columns : j \in ContentStart(i)..(ContentStart(i) + fieldWidths[i] - 1)}
      Separators == IF bordered
        THEN {1, Len(row)} \cup {CellStart(i) - padding - 1 : i \in 2..Count}
        ELSE {}
  IN /\ Len(row) = 2 * edge + PrefixWidth(cellWidths, Count) + (Count - 1) * gapWidth
     /\ \A j \in 1..Len(row) :
          IF j \in Separators THEN row[j] = "|"
          ELSE IF ContentColumns(j) # {}
               THEN \E i \in ContentColumns(j) : row[j] = Markers[i]
               ELSE row[j] = " "

BorderGeometry ==
  IF bordered
  THEN LET Intersections == {1 + PrefixWidth(widths, i) + i * (2 * padding + 1) : i \in 0..Count}
       IN /\ Len(border) = 1 + PrefixWidth(widths, Count) + Count * (2 * padding + 1)
          /\ \A j \in 1..Len(border) :
               border[j] = (IF j \in Intersections THEN "+" ELSE "-")
          /\ (\A i \in Columns : fieldWidths[i] <= widths[i]) =>
               /\ Len(row) = Len(border)
               /\ \A j \in 1..Len(border) : (border[j] = "+") <=> (row[j] = "|")
  ELSE border = <<>>

OverflowShiftsOnlyThisRow ==
  LET overflow == [i \in Columns |-> CellWidth(i) - widths[i]]
      Intersection(i) == 1 + PrefixWidth(widths, i) + i * (2 * padding + 1)
      FitLine == Line(fitRow)
      OverflowLine == Line(row)
      Transcript == FitLine \o OverflowLine \o FitLine
      Length == CASE rowsPrinted = 0 -> 0
                  [] rowsPrinted = 1 -> Len(FitLine)
                  [] rowsPrinted = 2 -> Len(FitLine) + Len(OverflowLine)
                  [] OTHER -> Len(Transcript)
  IN /\ complete = (rowsPrinted = 3)
     /\ printed = SubSeq(Transcript, 1, Length)
     /\ Len(row) - Len(fitRow) = PrefixWidth(overflow, Count)
     /\ bordered =>
          /\ Len(fitRow) = Len(border)
          /\ {j \in 1..Len(fitRow) : fitRow[j] = "|"} = {Intersection(i) : i \in 0..Count}
          /\ {j \in 1..Len(row) : row[j] = "|"} =
               {Intersection(i) + PrefixWidth(overflow, i) : i \in 0..Count}
=============================================================================
