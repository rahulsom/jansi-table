--------------------------- MODULE TableRendering ---------------------------
EXTENDS Naturals, Sequences

VARIABLES widths, fieldWidths, alignments, padding, bordered, row, border

(* Each initial state is a complete rendering case. Column i uses its own
   marker so that the position and order of its content can be checked. *)
Sizes == 0..2
Markers == <<"A", "B">>
Count == Len(widths)
Columns == 1..Count
Repeat(glyph, count) == [j \in 1..count |-> glyph]
Max(a, b) == IF a >= b THEN a ELSE b
CellWidth(i) == Max(widths[i], fieldWidths[i])
Gap == Repeat(" ", padding)

Cell(i) ==
  LET content == Repeat(Markers[i], fieldWidths[i])
      slack == Repeat(" ", CellWidth(i) - fieldWidths[i])
  IN IF alignments[i] = "RIGHT" THEN slack \o content ELSE content \o slack

RECURSIVE Join(_, _)
Join(parts, separator) ==
  IF Len(parts) = 1 THEN Head(parts)
  ELSE Head(parts) \o separator \o Join(Tail(parts), separator)

Row ==
  LET parts == [i \in Columns |-> Cell(i)]
  IN IF bordered
     THEN <<"|">> \o Gap \o Join(parts, Gap \o <<"|">> \o Gap) \o Gap \o <<"|">>
     ELSE Join(parts, Gap \o Gap)

Border ==
  IF bordered
  THEN <<"+">> \o Join([i \in Columns |-> Repeat("-", widths[i] + 2 * padding)],
                       <<"+">>) \o <<"+">>
  ELSE <<>>

Init ==
  \E n \in 1..Len(Markers) :
    /\ widths \in [1..n -> Sizes]
    /\ fieldWidths \in [1..n -> Sizes]
    /\ alignments \in [1..n -> {"LEFT", "RIGHT"}]
    /\ padding \in 0..1
    /\ bordered \in BOOLEAN
    /\ row = Row
    /\ border = Border

Next == UNCHANGED <<widths, fieldWidths, alignments, padding, bordered, row, border>>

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
=============================================================================
